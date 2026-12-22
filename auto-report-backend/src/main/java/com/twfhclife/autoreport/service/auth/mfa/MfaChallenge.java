package com.twfhclife.autoreport.service.auth.mfa;

/**
 * 回給前端的 MFA 挑戰資訊。
 *
 * @param mfaToken      第二步驗證時要帶回來的識別碼
 * @param channel       發送管道（sms / mail）
 * @param maskedTarget  遮罩後的收件位址
 * @param otpExpiresIn  驗證碼有效秒數
 * @param resendAfter   幾秒後可重新發送
 */
public record MfaChallenge(String mfaToken, String channel, String maskedTarget,
                           long otpExpiresIn, long resendAfter) {
}
