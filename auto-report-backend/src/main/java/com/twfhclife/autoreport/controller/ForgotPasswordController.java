package com.twfhclife.autoreport.controller;

import com.twfhclife.autoreport.service.auth.forgot.ForgotPasswordService;
import com.twfhclife.autoreport.service.auth.mfa.MfaChallenge;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 忘記密碼：帳號＋圖形驗證碼 → OTP → 重設密碼並解鎖。掛在 /api/auth/ 底下，不需要 JWT。
 * 圖形驗證碼沿用 {@code GET /api/auth/captcha}；錯誤格式同 {@link AuthController}（{@link AuthExceptionHandler}）。
 */
@RestController
@RequestMapping("/api/auth/forgot-password")
@RequiredArgsConstructor
public class ForgotPasswordController {

    private final ForgotPasswordService forgotPasswordService;

    /** 第一步：檢核帳號並發送 OTP。 */
    @PostMapping
    public MfaChallenge start(@RequestBody StartRequest request) {
        return forgotPasswordService.start(request.username(), request.captchaId(), request.captchaCode());
    }

    /** 第二步：驗證 OTP，通過後回傳重設憑證。 */
    @PostMapping("/otp/verify")
    public ForgotPasswordService.ResetTicket verifyOtp(@RequestBody AuthController.OtpVerifyRequest request) {
        return forgotPasswordService.verifyOtp(request.mfaToken(), request.otpCode());
    }

    @PostMapping("/otp/resend")
    public MfaChallenge resendOtp(@RequestBody AuthController.OtpResendRequest request) {
        return forgotPasswordService.resendOtp(request.mfaToken());
    }

    /** 第三步：設定新密碼並解鎖帳號。 */
    @PostMapping("/reset")
    public ResetResponse reset(@RequestBody ResetRequest request) {
        forgotPasswordService.reset(request.resetToken(), request.newPassword(), request.confirmPassword());
        return new ResetResponse(true);
    }

    public record StartRequest(String username, String captchaId, String captchaCode) {
    }

    public record ResetRequest(String resetToken, String newPassword, String confirmPassword) {
    }

    public record ResetResponse(boolean success) {
    }
}
