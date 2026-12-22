package com.twfhclife.autoreport.service.auth.mfa;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** 待驗證的 MFA 挑戰，存在 Redis，key 為 {@code mfa:challenge:<mfaToken>}。 */
@Component
@RequiredArgsConstructor
public class MfaChallengeStore {

    private static final String KEY_PREFIX = "mfa:challenge:";
    private static final String F_USERNAME = "username";
    private static final String F_CHANNEL = "channel";
    private static final String F_OTP_HASH = "otpHash";
    private static final String F_SENT_AT = "sentAt";
    private static final String F_ATTEMPTS = "attempts";
    private static final String F_RESENDS = "resends";

    private final StringRedisTemplate redisTemplate;

    public record Stored(String username, String channel, String otpHash, long sentAt, int attempts, int resends) {
    }

    public void save(String token, Stored stored, Duration ttl) {
        String key = KEY_PREFIX + token;
        Map<String, String> fields = new HashMap<>();
        fields.put(F_USERNAME, stored.username());
        fields.put(F_CHANNEL, stored.channel());
        fields.put(F_OTP_HASH, stored.otpHash());
        fields.put(F_SENT_AT, String.valueOf(stored.sentAt()));
        fields.put(F_ATTEMPTS, String.valueOf(stored.attempts()));
        fields.put(F_RESENDS, String.valueOf(stored.resends()));
        redisTemplate.delete(key);
        redisTemplate.opsForHash().putAll(key, fields);
        redisTemplate.expire(key, ttl);
    }

    public Optional<Stored> find(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Map<Object, Object> fields = redisTemplate.opsForHash().entries(KEY_PREFIX + token);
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

    /** 驗證次數 +1，回傳累計次數。 */
    public long incrementAttempts(String token) {
        Long value = redisTemplate.opsForHash().increment(KEY_PREFIX + token, F_ATTEMPTS, 1);
        return value != null ? value : Long.MAX_VALUE;
    }

    public void delete(String token) {
        redisTemplate.delete(KEY_PREFIX + token);
    }
}
