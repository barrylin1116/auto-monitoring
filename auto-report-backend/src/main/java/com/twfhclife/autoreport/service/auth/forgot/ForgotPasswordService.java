package com.twfhclife.autoreport.service.auth.forgot;

import com.twfhclife.autoreport.config.AuthProperties;
import com.twfhclife.autoreport.entity.primary.User;
import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.repository.jpa.primary.UserRepository;
import com.twfhclife.autoreport.service.CaptchaService;
import com.twfhclife.autoreport.service.auth.mfa.MfaChallenge;
import com.twfhclife.autoreport.service.auth.mfa.MfaPurpose;
import com.twfhclife.autoreport.service.auth.mfa.MfaService;
import com.twfhclife.autoreport.service.auth.password.PasswordChange;
import com.twfhclife.autoreport.service.auth.password.PasswordPolicy;
import com.twfhclife.autoreport.service.auth.password.PasswordResetter;
import com.twfhclife.autoreport.service.auth.policy.RuleChain;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * 忘記密碼流程協調者（Facade），參考 MISAPI 的 checkaccount → OTP → updatePassword(action 1)：
 * <ol>
 *   <li>{@link #start}：圖形驗證碼 → 帳號檢核（{@link ForgotPasswordRule}）→ 發送 OTP（{@link MfaPurpose#FORGOT_PASSWORD}）</li>
 *   <li>{@link #verifyOtp}：OTP 通過後核發一次性的重設憑證</li>
 *   <li>{@link #reset}：新密碼規則（{@link PasswordPolicy}）→ 消耗憑證 → 重設密碼（{@link PasswordResetter}）→ 解鎖（{@link AccountUnlocker}）</li>
 * </ol>
 * 不論 {@code app.auth.mfa.enabled} 為何，忘記密碼一律要通過 OTP。帳號一律取自 Redis 中的挑戰／憑證，不採信前端。
 */
@Slf4j
@Service
public class ForgotPasswordService {

    private static final String LOG_TAG = "[ForgotPassword]";
    private static final MfaPurpose PURPOSE = MfaPurpose.FORGOT_PASSWORD;

    private final CaptchaService captchaService;
    private final UserRepository userRepository;
    private final RuleChain<ForgotPasswordContext> accountRules;
    private final MfaService mfaService;
    private final PasswordResetTicketStore ticketStore;
    private final PasswordPolicy passwordPolicy;
    private final PasswordResetter passwordResetter;
    private final AccountUnlocker accountUnlocker;
    private final AuthProperties authProperties;

    public ForgotPasswordService(CaptchaService captchaService,
                                 UserRepository userRepository,
                                 List<ForgotPasswordRule> accountRules,
                                 MfaService mfaService,
                                 PasswordResetTicketStore ticketStore,
                                 PasswordPolicy passwordPolicy,
                                 PasswordResetter passwordResetter,
                                 AccountUnlocker accountUnlocker,
                                 AuthProperties authProperties) {
        this.captchaService = captchaService;
        this.userRepository = userRepository;
        this.accountRules = new RuleChain<>(LOG_TAG, accountRules);
        this.mfaService = mfaService;
        this.ticketStore = ticketStore;
        this.passwordPolicy = passwordPolicy;
        this.passwordResetter = passwordResetter;
        this.accountUnlocker = accountUnlocker;
        this.authProperties = authProperties;
    }

    /** 第一步：帳號＋圖形驗證碼，通過後發送 OTP。 */
    public MfaChallenge start(String username, String captchaId, String captchaCode) {
        if (!captchaService.validate(captchaId, captchaCode)) {
            throw new LoginBizException(HttpStatus.BAD_REQUEST, "CAPTCHA_INVALID", "驗證碼錯誤或已失效");
        }
        String account = username == null ? "" : username.trim();
        log.info("{} 收到忘記密碼申請. 帳號: {}", LOG_TAG, account);

        User user = account.isEmpty() ? null : userRepository.getUserByAccount(account);
        accountRules.check(new ForgotPasswordContext(account, user), account);
        return mfaService.start(PURPOSE, user);
    }

    public MfaChallenge resendOtp(String mfaToken) {
        return mfaService.resend(PURPOSE, mfaToken);
    }

    /** 第二步：驗證 OTP，通過後核發重設憑證。 */
    public ResetTicket verifyOtp(String mfaToken, String otpCode) {
        String username = mfaService.verify(PURPOSE, mfaToken, otpCode);
        long ttlSeconds = authProperties.getPasswordReset().getTicketTtlSeconds();
        String ticket = ticketStore.issue(username, Duration.ofSeconds(ttlSeconds));
        log.info("{} 帳號 {} OTP 通過，已核發重設憑證（{} 秒內有效）", LOG_TAG, username, ttlSeconds);
        return new ResetTicket(ticket, username, ttlSeconds);
    }

    /** 第三步：設定新密碼並解鎖帳號。 */
    public void reset(String resetToken, String newPassword, String confirmPassword) {
        String username = ticketStore.peek(resetToken).orElseThrow(ForgotPasswordService::ticketExpired);

        // 先檢核規則再消耗憑證：密碼不符規則時使用者可直接修改重送
        passwordPolicy.check(new PasswordChange(username, newPassword, confirmPassword));

        PasswordResetTicketStore.Taken taken = ticketStore.take(resetToken)
                .orElseThrow(ForgotPasswordService::ticketExpired);
        try {
            passwordResetter.reset(username, newPassword);
        } catch (RuntimeException e) {
            ticketStore.restore(taken);
            throw e;
        }

        User user = userRepository.getUserByAccount(username);
        if (user == null || !accountUnlocker.unlock(user, newPassword)) {
            log.error("{} 帳號 {} 密碼已重設，但帳號狀態回寫失敗", LOG_TAG, username);
            throw new LoginBizException(HttpStatus.BAD_GATEWAY, "ACCOUNT_UNLOCK_FAILED",
                    "密碼已重設，但帳號解鎖失敗，請聯絡系統管理員");
        }
        log.info("{} 帳號 {} 密碼重設並解鎖完成", LOG_TAG, username);
    }

    private static LoginBizException ticketExpired() {
        return new LoginBizException(HttpStatus.FORBIDDEN, "FORGOT_RESET_EXPIRED", "驗證時效已過期，請重新操作忘記密碼");
    }

    /**
     * @param resetToken 第三步要帶回來的一次性憑證
     * @param username   帳號（顯示用）
     * @param expiresIn  憑證有效秒數
     */
    public record ResetTicket(String resetToken, String username, long expiresIn) {
    }
}
