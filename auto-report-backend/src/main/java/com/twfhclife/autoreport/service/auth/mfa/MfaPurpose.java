package com.twfhclife.autoreport.service.auth.mfa;

import com.twfhclife.autoreport.config.AuthProperties;

/**
 * 觸發 MFA（OTP）的操作行為。
 * <ul>
 *   <li>Redis key 依用途分開命名空間：{@code mfa:<code>:challenge:<token>}，登入的 mfaToken 不能拿去做忘記密碼，反之亦然</li>
 *   <li>log 一律帶 {@link #logTag()}，例如 {@code [MFA][LOGIN]}、{@code [MFA][FORGOT_PASSWORD]}</li>
 *   <li>簡訊／Email 內容與流程失效時的提示，依用途各自定義</li>
 * </ul>
 * 用途由後端 endpoint 決定，不接受前端傳入，避免被拿來切換到其他流程。
 * 新增用途時加一個常數並實作 {@link #message}，MfaService 與 MfaChallengeStore 不需要修改。
 */
public enum MfaPurpose {

    LOGIN("login", "登入", "請重新登入") {
        @Override
        OtpMessage message(AuthProperties.Mfa mfa, String otp, long ttlSeconds) {
            return new OtpMessage(mfa.getMailSubject(),
                    OtpTemplates.render(mfa.getMailTemplate(), otp, ttlSeconds),
                    OtpTemplates.render(mfa.getSmsTemplate(), otp, ttlSeconds));
        }
    },

    FORGOT_PASSWORD("forgot_password", "忘記密碼", "請重新操作忘記密碼") {
        @Override
        OtpMessage message(AuthProperties.Mfa mfa, String otp, long ttlSeconds) {
            return new OtpMessage(mfa.getForgotPasswordMailSubject(),
                    OtpTemplates.render(mfa.getForgotPasswordMailTemplate(), otp, ttlSeconds),
                    OtpTemplates.render(mfa.getForgotPasswordSmsTemplate(), otp, ttlSeconds));
        }
    };

    private final String code;
    private final String description;
    private final String restartHint;

    MfaPurpose(String code, String description, String restartHint) {
        this.code = code;
        this.description = description;
        this.restartHint = restartHint;
    }

    /** Redis key 使用的區段。 */
    public String code() {
        return code;
    }

    public String description() {
        return description;
    }

    /** 流程失效時提示使用者的下一步，例如「請重新登入」。 */
    public String restartHint() {
        return restartHint;
    }

    public String logTag() {
        return "[MFA][" + name() + "]";
    }

    /** 依用途組出簡訊／Email 內容。 */
    abstract OtpMessage message(AuthProperties.Mfa mfa, String otp, long ttlSeconds);
}
