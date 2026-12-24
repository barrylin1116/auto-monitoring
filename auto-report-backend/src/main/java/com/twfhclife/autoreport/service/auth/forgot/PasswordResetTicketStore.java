package com.twfhclife.autoreport.service.auth.forgot;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 忘記密碼 OTP 通過後核發的重設憑證：{@code mfa:forgot_password:reset-ticket:<ticket>} → 帳號。
 * 做法同 MISAPI MFATokenService：重設前原子取出（同一張憑證只能重設一次），重設失敗時以剩餘時效歸還。
 */
@Component
@RequiredArgsConstructor
public class PasswordResetTicketStore {

    private static final String KEY_PREFIX = "mfa:forgot_password:reset-ticket:";
    private static final int ISSUE_RETRIES = 3;

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> TAKE = takeScript();

    private final StringRedisTemplate redisTemplate;

    /** 已取出的憑證，失敗時用 remainingTtl 歸還。 */
    public record Taken(String ticket, String username, Duration remainingTtl) {
    }

    public String issue(String username, Duration ttl) {
        for (int i = 0; i < ISSUE_RETRIES; i++) {
            String ticket = UUID.randomUUID().toString();
            if (Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(KEY_PREFIX + ticket, username, ttl))) {
                return ticket;
            }
        }
        throw new IllegalStateException("無法核發重設憑證");
    }

    /** 只查看不消耗（密碼規則檢核前用來確認憑證仍有效）。 */
    public Optional<String> peek(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(redisTemplate.opsForValue().get(KEY_PREFIX + ticket));
    }

    /** 原子取出並刪除。 */
    public Optional<Taken> take(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            return Optional.empty();
        }
        List<?> result = redisTemplate.execute(TAKE, List.of(KEY_PREFIX + ticket));
        if (result == null || result.size() < 2) {
            return Optional.empty();
        }
        long ttlMillis = Long.parseLong(String.valueOf(result.get(1)));
        return Optional.of(new Taken(ticket, (String) result.get(0), Duration.ofMillis(Math.max(ttlMillis, 1000))));
    }

    /** 重設失敗時歸還，讓使用者不必重跑 OTP 就能再試。 */
    public void restore(Taken taken) {
        redisTemplate.opsForValue().setIfAbsent(KEY_PREFIX + taken.ticket(), taken.username(), taken.remainingTtl());
    }

    @SuppressWarnings("rawtypes")
    private static RedisScript<List> takeScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("redis/mfa/take.lua"));
        script.setResultType(List.class);
        return script;
    }
}
