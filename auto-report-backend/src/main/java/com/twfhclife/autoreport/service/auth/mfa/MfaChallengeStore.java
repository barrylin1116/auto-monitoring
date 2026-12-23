package com.twfhclife.autoreport.service.auth.mfa;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * 待驗證的 MFA 挑戰（Repository）。Redis key 依 {@link MfaPurpose} 分開：
 * <ul>
 *   <li>{@code mfa:<purpose>:challenge:<token>}：Hash，挑戰內容（owner、username、channel、otpHash、sentAt、attempts、resends）</li>
 *   <li>{@code mfa:<purpose>:user:<owner>}：帳號目前唯一有效的 token。同帳號建立新挑戰時舊的會被作廢</li>
 * </ul>
 * 每個寫入動作都是一支 Lua script（{@code resources/redis/mfa/*.lua}），一次往返完成且不會被其他請求插隊。
 * Spring 會快取 script 的 SHA1，之後以 EVALSHA 執行。
 * <p>
 * 不同使用者不會取到同一組資料：token 由後端以 SecureRandom 產生（UUID v4），建立時 key 已存在就拒絕、不覆蓋；
 * 驗證與重送時還要確認帳號指標仍指向這個 token；帳號一律取自 Redis，不採信前端傳入的值。
 */
@Component
@RequiredArgsConstructor
public class MfaChallengeStore {

    private static final String F_OWNER = "owner";
    private static final String F_USERNAME = "username";
    private static final String F_CHANNEL = "channel";
    private static final String F_OTP_HASH = "otpHash";
    private static final String F_SENT_AT = "sentAt";
    private static final String F_ATTEMPTS = "attempts";
    private static final String F_RESENDS = "resends";

    private static final RedisScript<Long> CREATE = script("create", Long.class);
    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> REISSUE = script("reissue", List.class);
    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> ATTEMPT = script("attempt", List.class);
    private static final RedisScript<Long> DISCARD = script("discard", Long.class);

    private final StringRedisTemplate redisTemplate;

    public record Stored(String username, String channel, String otpHash, long sentAt, int attempts, int resends) {
    }

    /** 佔用一次驗證機會的結果。attempts 為 -1 代表挑戰不存在或已被取代；-2 代表超過次數上限、已作廢。 */
    public record Attempt(long attempts, String otpHash, String username) {

        public boolean missing() {
            return attempts == -1;
        }

        public boolean exceeded() {
            return attempts == -2;
        }
    }

    /** 重新發送的結果。resends 為 -1 不存在、-2 太頻繁（waitMillis 為剩餘等待時間）、-3 次數已達上限（已作廢）。 */
    public record Reissue(long resends, long waitMillis) {
    }

    /**
     * 建立挑戰，同帳號舊的挑戰會一併作廢。
     *
     * @return false 代表 token 已被使用（極少發生），呼叫端應換一個 token 重試
     */
    public boolean create(MfaPurpose purpose, String token, Stored stored, Duration ttl) {
        String owner = owner(stored.username());
        List<String> args = new ArrayList<>(List.of(token, String.valueOf(ttl.toMillis()), challengePrefix(purpose)));
        addField(args, F_OWNER, owner);
        addField(args, F_USERNAME, stored.username());
        addField(args, F_CHANNEL, stored.channel());
        addField(args, F_OTP_HASH, stored.otpHash());
        addField(args, F_SENT_AT, String.valueOf(stored.sentAt()));
        addField(args, F_ATTEMPTS, String.valueOf(stored.attempts()));
        addField(args, F_RESENDS, String.valueOf(stored.resends()));
        Long created = redisTemplate.execute(CREATE,
                List.of(challengeKey(purpose, token), userKey(purpose, owner)), args.toArray());
        return Long.valueOf(1L).equals(created);
    }

    public Optional<Stored> find(MfaPurpose purpose, String token) {
        if (isBlank(token)) {
            return Optional.empty();
        }
        Map<Object, Object> fields = redisTemplate.opsForHash().entries(challengeKey(purpose, token));
        if (fields.isEmpty() || fields.get(F_OTP_HASH) == null) {
            return Optional.empty();
        }
        return Optional.of(new Stored(
                (String) fields.get(F_USERNAME),
                (String) fields.get(F_CHANNEL),
                (String) fields.get(F_OTP_HASH),
                Long.parseLong((String) fields.get(F_SENT_AT)),
                Integer.parseInt((String) fields.get(F_ATTEMPTS)),
                Integer.parseInt((String) fields.get(F_RESENDS))));
    }

    /** 檢查重送間隔與次數，通過就換上新的驗證碼雜湊，並把驗證次數歸零。 */
    public Reissue reissue(MfaPurpose purpose, String token, String otpHash, long nowMillis,
                           Duration interval, int maxResends, Duration ttl) {
        List<?> result = redisTemplate.execute(REISSUE, List.of(challengeKey(purpose, token)),
                token, userPrefix(purpose), String.valueOf(ttl.toMillis()), String.valueOf(nowMillis),
                String.valueOf(interval.toMillis()), String.valueOf(maxResends), otpHash);
        if (result == null || result.size() < 2) {
            return new Reissue(-1, 0);
        }
        return new Reissue(toLong(result.get(0)), toLong(result.get(1)));
    }

    /** 驗證次數 +1，並取回比對所需的資料。 */
    public Attempt attempt(MfaPurpose purpose, String token, int maxAttempts) {
        if (isBlank(token)) {
            return new Attempt(-1, null, null);
        }
        List<?> result = redisTemplate.execute(ATTEMPT, List.of(challengeKey(purpose, token)),
                token, userPrefix(purpose), String.valueOf(maxAttempts));
        if (result == null || result.isEmpty()) {
            return new Attempt(-1, null, null);
        }
        long attempts = toLong(result.get(0));
        if (attempts < 0 || result.size() < 3) {
            return new Attempt(attempts < 0 ? attempts : -1, null, null);
        }
        return new Attempt(attempts, (String) result.get(1), (String) result.get(2));
    }

    /**
     * 驗證成功時消耗挑戰：只有 otpHash 仍相符時才刪除。
     *
     * @return false 代表已被其他請求消耗或已失效
     */
    public boolean consume(MfaPurpose purpose, String token, String expectedOtpHash) {
        return discard(purpose, token, expectedOtpHash);
    }

    /** 作廢挑戰（流程失效、帳號不存在等）。 */
    public void delete(MfaPurpose purpose, String token) {
        discard(purpose, token, "");
    }

    private boolean discard(MfaPurpose purpose, String token, String expectedOtpHash) {
        if (isBlank(token)) {
            return false;
        }
        Long deleted = redisTemplate.execute(DISCARD, List.of(challengeKey(purpose, token)),
                token, userPrefix(purpose), expectedOtpHash);
        return Long.valueOf(1L).equals(deleted);
    }

    private static String challengePrefix(MfaPurpose purpose) {
        return "mfa:" + purpose.code() + ":challenge:";
    }

    private static String userPrefix(MfaPurpose purpose) {
        return "mfa:" + purpose.code() + ":user:";
    }

    private static String challengeKey(MfaPurpose purpose, String token) {
        return challengePrefix(purpose) + token;
    }

    private static String userKey(MfaPurpose purpose, String owner) {
        return userPrefix(purpose) + owner;
    }

    /** 帳號比對不分大小寫（與 UserRepository 的 LOWER 查詢一致）。 */
    private static String owner(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static void addField(List<String> args, String field, String value) {
        args.add(field);
        args.add(value == null ? "" : value);
    }

    private static long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static <T> RedisScript<T> script(String name, Class<T> resultType) {
        DefaultRedisScript<T> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("redis/mfa/" + name + ".lua"));
        script.setResultType(resultType);
        return script;
    }
}
