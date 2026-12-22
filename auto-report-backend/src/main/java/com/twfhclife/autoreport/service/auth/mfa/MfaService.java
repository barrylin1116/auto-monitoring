package com.twfhclife.autoreport.service.auth.mfa;

import com.twfhclife.autoreport.config.AuthProperties;
import com.twfhclife.autoreport.entity.primary.User;
import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.repository.jpa.primary.UserRepository;
import com.twfhclife.autoreport.service.CommonService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.UUID;

/**
 * MFA（OTP）流程：帳密通過後發送驗證碼 → 使用者輸入驗證碼 → 通過後才發 JWT。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MfaService {

    private final AuthProperties authProperties;
    private final OtpSenderResolver senderResolver;
    private final MfaChallengeStore challengeStore;
    private final CommonService commonService;
    private final UserRepository userRepository;

    public boolean isEnabled() {
        return authProperties.getMfa().isEnabled();
    }

    /** 帳密驗證通過後建立挑戰並發送驗證碼。 */
    public MfaChallenge start(User user) {
        return issue(UUID.randomUUID().toString(), user, 0);
    }

    /** 重新發送驗證碼（沿用同一個 mfaToken）。 */
    public MfaChallenge resend(String mfaToken) {
        AuthProperties.Mfa mfa = authProperties.getMfa();
        MfaChallengeStore.Stored stored = require(mfaToken);

        long elapsed = (System.currentTimeMillis() - stored.sentAt()) / 1000;
        if (elapsed < mfa.getResendIntervalSeconds()) {
            throw new LoginBizException(HttpStatus.TOO_MANY_REQUESTS, "MFA_RESEND_TOO_FREQUENT",
                    "請於 " + (mfa.getResendIntervalSeconds() - elapsed) + " 秒後再重新發送");
        }
        if (stored.resends() >= mfa.getMaxResends()) {
            challengeStore.delete(mfaToken);
            throw new LoginBizException(HttpStatus.FORBIDDEN, "MFA_RESEND_EXCEEDED",
                    "重新發送次數已達上限，請重新登入");
        }

        User user = userRepository.getUserByAccount(stored.username());
        if (user == null) {
            challengeStore.delete(mfaToken);
            throw expired();
        }
        return issue(mfaToken, user, stored.resends() + 1);
    }

    /**
     * 驗證 OTP，成功回傳帳號。
     */
    public String verify(String mfaToken, String otpCode) {
        AuthProperties.Mfa mfa = authProperties.getMfa();
        MfaChallengeStore.Stored stored = require(mfaToken);

        long attempts = challengeStore.incrementAttempts(mfaToken);
        if (attempts > mfa.getMaxAttempts()) {
            challengeStore.delete(mfaToken);
            throw new LoginBizException(HttpStatus.FORBIDDEN, "MFA_ATTEMPTS_EXCEEDED",
                    "驗證碼錯誤次數過多，請重新登入");
        }

        String input = otpCode == null ? "" : otpCode.trim();
        boolean matched = MessageDigest.isEqual(
                hash(mfaToken, input).getBytes(StandardCharsets.UTF_8),
                stored.otpHash().getBytes(StandardCharsets.UTF_8));
        if (!matched) {
            long remaining = mfa.getMaxAttempts() - attempts;
            if (remaining <= 0) {
                challengeStore.delete(mfaToken);
                throw new LoginBizException(HttpStatus.FORBIDDEN, "MFA_ATTEMPTS_EXCEEDED",
                        "驗證碼錯誤次數過多，請重新登入");
            }
            log.info("[MFA] 帳號 {} OTP 驗證失敗，第 {} 次", stored.username(), attempts);
            throw new LoginBizException(HttpStatus.UNAUTHORIZED, "MFA_OTP_INVALID",
                    "驗證碼錯誤，還可再試 " + remaining + " 次");
        }

        challengeStore.delete(mfaToken);
        log.info("[MFA] 帳號 {} OTP 驗證通過", stored.username());
        return stored.username();
    }

    private MfaChallenge issue(String mfaToken, User user, int resends) {
        AuthProperties.Mfa mfa = authProperties.getMfa();
        OtpSender sender = senderResolver.resolve(user);
        String otp = randomOtp(mfa.getOtpLength());

        try {
            sender.send(user, otp, mfa.getOtpTtlSeconds());
        } catch (Exception e) {
            log.error("[MFA] 帳號 {} 透過 {} 發送驗證碼失敗：{}", user.getUserId(), sender.channel(), e.getMessage(), e);
            throw new LoginBizException(HttpStatus.SERVICE_UNAVAILABLE, "MFA_SEND_FAILED", "驗證碼發送失敗，請稍後再試");
        }
        if (mfa.isLogOtp()) {
            log.info("[MFA][僅限開發環境] 帳號 {} 的驗證碼：{}", user.getUserId(), otp);
        }

        challengeStore.save(mfaToken,
                new MfaChallengeStore.Stored(user.getUserId(), sender.channel(), hash(mfaToken, otp),
                        System.currentTimeMillis(), 0, resends),
                Duration.ofSeconds(mfa.getOtpTtlSeconds()));
        log.info("[MFA] 帳號 {} 已透過 {} 發送驗證碼", user.getUserId(), sender.channel());

        return new MfaChallenge(mfaToken, sender.channel(), sender.maskedTarget(user),
                mfa.getOtpTtlSeconds(), mfa.getResendIntervalSeconds());
    }

    private MfaChallengeStore.Stored require(String mfaToken) {
        return challengeStore.find(mfaToken).orElseThrow(this::expired);
    }

    private LoginBizException expired() {
        return new LoginBizException(HttpStatus.FORBIDDEN, "MFA_EXPIRED", "驗證碼已失效，請重新登入");
    }

    private String randomOtp(int length) {
        try {
            return commonService.getRandom(length);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("無法產生驗證碼", e);
        }
    }

    private static String hash(String salt, String otp) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((salt + ":" + otp).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
