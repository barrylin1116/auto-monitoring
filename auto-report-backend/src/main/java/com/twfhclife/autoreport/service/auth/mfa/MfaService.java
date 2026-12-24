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
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * MFA（OTP）流程：建立挑戰並發送驗證碼 → 使用者輸入驗證碼 → 驗證通過後回傳帳號，由呼叫端決定下一步
 * （登入發 JWT、忘記密碼發重設憑證）。所有方法都要指定 {@link MfaPurpose}，不同用途的挑戰互不相通。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MfaService {

    /** token 碰撞時的重試次數（UUID v4 實務上不會碰撞，只是保險）。 */
    private static final int CREATE_RETRIES = 3;

    private final AuthProperties authProperties;
    private final OtpSenderResolver senderResolver;
    private final MfaChallengeStore challengeStore;
    private final CommonService commonService;
    private final UserRepository userRepository;

    public boolean isEnabled() {
        return authProperties.getMfa().isEnabled();
    }

    /** 建立挑戰並發送驗證碼。同帳號同用途舊的挑戰會被作廢。 */
    public MfaChallenge start(MfaPurpose purpose, User user) {
        AuthProperties.Mfa mfa = authProperties.getMfa();
        List<OtpSender> senders = senderResolver.resolveAll(user);
        String otp = randomOtp(mfa.getOtpLength());

        String mfaToken = null;
        for (int i = 0; i < CREATE_RETRIES && mfaToken == null; i++) {
            String candidate = UUID.randomUUID().toString();
            MfaChallengeStore.Stored stored = new MfaChallengeStore.Stored(user.getUserId(), channels(senders),
                    hash(candidate, otp), System.currentTimeMillis(), 0, 0);
            if (challengeStore.create(purpose, candidate, stored, otpTtl())) {
                mfaToken = candidate;
            } else {
                log.warn("{} mfaToken 碰撞，重新產生. 帳號: {}", purpose.logTag(), user.getUserId());
            }
        }
        if (mfaToken == null) {
            throw new IllegalStateException("無法建立 MFA 挑戰");
        }

        // 先存再送：全部管道都發送失敗時作廢挑戰，避免留下使用者收不到驗證碼的挑戰
        List<OtpSender> sent = sendAll(purpose, senders, user, otp, mfaToken);
        if (sent.isEmpty()) {
            challengeStore.delete(purpose, mfaToken);
            throw sendFailed();
        }
        log.info("{} 帳號 {} 已建立挑戰. mfaToken: {}", purpose.logTag(), user.getUserId(), mask(mfaToken));
        return toChallenge(mfaToken, sent, user);
    }

    /** 重新發送驗證碼（沿用同一個 mfaToken，間隔與次數檢查在 Redis 端原子完成）。 */
    public MfaChallenge resend(MfaPurpose purpose, String mfaToken) {
        AuthProperties.Mfa mfa = authProperties.getMfa();
        MfaChallengeStore.Stored stored = challengeStore.find(purpose, mfaToken)
                .orElseThrow(() -> expired(purpose));

        User user = userRepository.getUserByAccount(stored.username());
        if (user == null) {
            challengeStore.delete(purpose, mfaToken);
            throw expired(purpose);
        }
        List<OtpSender> senders = senderResolver.resolveAll(user);
        String otp = randomOtp(mfa.getOtpLength());

        MfaChallengeStore.Reissue reissue = challengeStore.reissue(purpose, mfaToken, hash(mfaToken, otp),
                System.currentTimeMillis(), Duration.ofSeconds(mfa.getResendIntervalSeconds()),
                mfa.getMaxResends(), otpTtl());
        if (reissue.resends() == -2) {
            long waitSeconds = Math.max(1, (reissue.waitMillis() + 999) / 1000);
            throw new LoginBizException(HttpStatus.TOO_MANY_REQUESTS, "MFA_RESEND_TOO_FREQUENT",
                    "請於 " + waitSeconds + " 秒後再重新發送");
        }
        if (reissue.resends() == -3) {
            log.info("{} 帳號 {} 重新發送次數已達上限，挑戰作廢. mfaToken: {}",
                    purpose.logTag(), stored.username(), mask(mfaToken));
            throw new LoginBizException(HttpStatus.FORBIDDEN, "MFA_RESEND_EXCEEDED",
                    "重新發送次數已達上限，" + purpose.restartHint());
        }
        if (reissue.resends() < 0) {
            throw expired(purpose);
        }

        // 新驗證碼已生效；發送失敗時使用者可在間隔後再重送
        log.info("{} 帳號 {} 第 {} 次重新發送驗證碼. mfaToken: {}",
                purpose.logTag(), user.getUserId(), reissue.resends(), mask(mfaToken));
        List<OtpSender> sent = sendAll(purpose, senders, user, otp, mfaToken);
        if (sent.isEmpty()) {
            throw sendFailed();
        }
        return toChallenge(mfaToken, sent, user);
    }

    /**
     * 驗證 OTP，成功回傳帳號（取自 Redis，不採信前端）。驗證碼只能成功使用一次。
     */
    public String verify(MfaPurpose purpose, String mfaToken, String otpCode) {
        AuthProperties.Mfa mfa = authProperties.getMfa();
        MfaChallengeStore.Attempt attempt = challengeStore.attempt(purpose, mfaToken, mfa.getMaxAttempts());
        if (attempt.exceeded()) {
            log.info("{} 驗證碼錯誤次數過多，挑戰作廢. mfaToken: {}", purpose.logTag(), mask(mfaToken));
            throw attemptsExceeded(purpose);
        }
        if (attempt.missing()) {
            log.info("{} 挑戰不存在、已逾時或已被較新的挑戰取代. mfaToken: {}", purpose.logTag(), mask(mfaToken));
            throw expired(purpose);
        }

        String input = otpCode == null ? "" : otpCode.trim();
        boolean matched = MessageDigest.isEqual(
                hash(mfaToken, input).getBytes(StandardCharsets.UTF_8),
                attempt.otpHash().getBytes(StandardCharsets.UTF_8));
        if (!matched) {
            long remaining = mfa.getMaxAttempts() - attempt.attempts();
            log.info("{} 帳號 {} OTP 驗證失敗，第 {} 次. mfaToken: {}",
                    purpose.logTag(), attempt.username(), attempt.attempts(), mask(mfaToken));
            if (remaining <= 0) {
                challengeStore.delete(purpose, mfaToken);
                throw attemptsExceeded(purpose);
            }
            throw new LoginBizException(HttpStatus.UNAUTHORIZED, "MFA_OTP_INVALID",
                    "驗證碼錯誤，還可再試 " + remaining + " 次");
        }

        // 以刪除結果確認由本請求消耗：同時送出的兩個正確請求只有一個成功
        if (!challengeStore.consume(purpose, mfaToken, attempt.otpHash())) {
            log.info("{} 帳號 {} 驗證碼已被其他請求使用. mfaToken: {}",
                    purpose.logTag(), attempt.username(), mask(mfaToken));
            throw expired(purpose);
        }
        log.info("{} 帳號 {} OTP 驗證通過. mfaToken: {}", purpose.logTag(), attempt.username(), mask(mfaToken));
        return attempt.username();
    }

    /**
     * 同一組驗證碼發到每個管道，個別管道失敗不影響其他管道。
     *
     * @return 發送成功（或 log-otp 下未實際發送）的管道；全部失敗時為空
     */
    private List<OtpSender> sendAll(MfaPurpose purpose, List<OtpSender> senders, User user, String otp,
                                    String mfaToken) {
        List<OtpSender> sent = new ArrayList<>();
        for (OtpSender sender : senders) {
            if (send(purpose, sender, user, otp, mfaToken)) {
                sent.add(sender);
            }
        }
        if (!sent.isEmpty() && sent.size() < senders.size()) {
            log.warn("{} 帳號 {} 部分管道發送失敗，成功：{}，應發送：{}. mfaToken: {}",
                    purpose.logTag(), user.getUserId(), channels(sent), channels(senders), mask(mfaToken));
        }
        if (!sent.isEmpty() && authProperties.getMfa().isLogOtp()) {
            log.info("{}[僅限開發環境] 帳號 {} 的驗證碼：{}", purpose.logTag(), user.getUserId(), otp);
        }
        return sent;
    }

    /**
     * 透過單一管道發送驗證碼並記錄結果。「已交付」只代表 SMTP／簡訊平台收下請求，不代表使用者已收到。
     *
     * @return 此管道是否可以讓使用者收到（或在 log-otp 下取得）驗證碼（發送失敗為 false）
     */
    private boolean send(MfaPurpose purpose, OtpSender sender, User user, String otp, String mfaToken) {
        AuthProperties.Mfa mfa = authProperties.getMfa();
        String target = sender.maskedTarget(user);
        boolean delivered;
        try {
            delivered = sender.send(user, purpose.message(mfa, otp, mfa.getOtpTtlSeconds()));
        } catch (Exception e) {
            log.error("{} 帳號 {} 透過 {} 發送驗證碼失敗，收件：{}，原因：{}. mfaToken: {}",
                    purpose.logTag(), user.getUserId(), sender.channel(), target, e.getMessage(), mask(mfaToken), e);
            return false;
        }
        if (delivered) {
            log.info("{} 帳號 {} 驗證碼已交付 {} 管道，收件：{}. mfaToken: {}",
                    purpose.logTag(), user.getUserId(), sender.channel(), target, mask(mfaToken));
        } else {
            log.warn("{} 帳號 {} 驗證碼未實際發送（{} 發送開關關閉，僅 log-otp），收件：{}. mfaToken: {}",
                    purpose.logTag(), user.getUserId(), sender.channel(), target, mask(mfaToken));
        }
        return true;
    }

    /** channel、maskedTarget 以實際發送成功的管道組成，多個管道時用「,」／「、」串接（例如 sms,mail）。 */
    private MfaChallenge toChallenge(String mfaToken, List<OtpSender> senders, User user) {
        AuthProperties.Mfa mfa = authProperties.getMfa();
        String targets = senders.stream().map(sender -> sender.maskedTarget(user)).collect(Collectors.joining("、"));
        return new MfaChallenge(mfaToken, channels(senders), targets,
                mfa.getOtpTtlSeconds(), mfa.getResendIntervalSeconds());
    }

    private static String channels(List<OtpSender> senders) {
        return senders.stream().map(OtpSender::channel).collect(Collectors.joining(","));
    }

    private Duration otpTtl() {
        return Duration.ofSeconds(authProperties.getMfa().getOtpTtlSeconds());
    }

    private static LoginBizException expired(MfaPurpose purpose) {
        return new LoginBizException(HttpStatus.FORBIDDEN, "MFA_EXPIRED", "驗證碼已失效，" + purpose.restartHint());
    }

    private static LoginBizException attemptsExceeded(MfaPurpose purpose) {
        return new LoginBizException(HttpStatus.FORBIDDEN, "MFA_ATTEMPTS_EXCEEDED",
                "驗證碼錯誤次數過多，" + purpose.restartHint());
    }

    private static LoginBizException sendFailed() {
        return new LoginBizException(HttpStatus.SERVICE_UNAVAILABLE, "MFA_SEND_FAILED", "驗證碼發送失敗，請稍後再試");
    }

    /** log 只留 token 前 8 碼，足以對照同一筆挑戰。 */
    static String mask(String token) {
        if (token == null || token.length() <= 8) {
            return "***";
        }
        return token.substring(0, 8) + "***";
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
