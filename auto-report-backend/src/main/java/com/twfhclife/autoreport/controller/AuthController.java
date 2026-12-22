package com.twfhclife.autoreport.controller;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.twfhclife.autoreport.service.AuthService;
import com.twfhclife.autoreport.service.CaptchaService;
import com.twfhclife.autoreport.service.auth.mfa.MfaChallenge;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.NoSuchAlgorithmException;


@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final CaptchaService captchaService;
    private final AuthService authService;

    
    @GetMapping("/captcha")
    public CaptchaResponse captcha() throws NoSuchAlgorithmException {
        CaptchaService.Captcha captcha = captchaService.generate();
        return new CaptchaResponse(captcha.captchaId(), captcha.imageBase64());
    }

    /** 第一步：帳號密碼。啟用 MFA 時回傳 mfaRequired=true 與 mfa 資訊，不含 token。 */
    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        return LoginResponse.of(authService.login(
                request.username(), request.password(), request.captchaId(), request.captchaCode()));
    }

    /** 第二步：驗證 OTP，通過後回傳 token。 */
    @PostMapping("/otp/verify")
    public LoginResponse verifyOtp(@RequestBody OtpVerifyRequest request) {
        return LoginResponse.of(authService.verifyOtp(request.mfaToken(), request.otpCode()));
    }

    @PostMapping("/otp/resend")
    public MfaChallenge resendOtp(@RequestBody OtpResendRequest request) {
        return authService.resendOtp(request.mfaToken());
    }

    public record CaptchaResponse(String captchaId, String captchaBase64) {
    }

    public record LoginRequest(String username, String password, String captchaId, String captchaCode) {
    }

    public record OtpVerifyRequest(String mfaToken, String otpCode) {
    }

    public record OtpResendRequest(String mfaToken) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LoginResponse(boolean mfaRequired, String token, String username, Long expiresIn, MfaChallenge mfa) {

        static LoginResponse of(AuthService.LoginResult result) {
            return new LoginResponse(result.isMfaRequired(), result.token(), result.username(),
                    result.expiresIn(), result.mfa());
        }
    }
}
