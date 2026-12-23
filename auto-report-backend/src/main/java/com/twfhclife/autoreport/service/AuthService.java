package com.twfhclife.autoreport.service;

import com.twfhclife.autoreport.entity.primary.User;
import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.repository.jpa.primary.UserRepository;
import com.twfhclife.autoreport.service.auth.login.LoginAttemptRecorder;
import com.twfhclife.autoreport.service.auth.login.LoginContext;
import com.twfhclife.autoreport.service.auth.login.LoginPolicy;
import com.twfhclife.autoreport.service.auth.mfa.MfaChallenge;
import com.twfhclife.autoreport.service.auth.mfa.MfaPurpose;
import com.twfhclife.autoreport.service.auth.mfa.MfaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * 登入流程協調者：圖形驗證碼 → 帳號規則（{@link LoginPolicy}）→ MFA（{@link MfaService}）→ 發 JWT。
 * 各項檢查的細節放在各自的規則／策略類別，這裡只負責串接步驟。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final CaptchaService captchaService;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final LoginPolicy loginPolicy;
    private final LoginAttemptRecorder attemptRecorder;
    private final MfaService mfaService;

    /**
     * 第一步：帳號密碼登入。啟用 MFA 時回傳 MFA 挑戰，否則直接回傳 JWT。
     */
    public LoginResult login(String username, String password, String captchaId, String captchaCode) {
        if (!captchaService.validate(captchaId, captchaCode)) {
            throw new LoginBizException(HttpStatus.BAD_REQUEST, "CAPTCHA_INVALID", "驗證碼錯誤或已失效");
        }

        User user = userRepository.getUserByAccount(username);
        LoginContext context = new LoginContext(username, password, user);
        try {
            loginPolicy.check(context);
        } catch (LoginBizException e) {
            attemptRecorder.onFailure(user);
            throw e;
        } catch (RuntimeException e) {
            attemptRecorder.onError(user);
            throw e;
        }
        attemptRecorder.onSuccess(user);

        if (mfaService.isEnabled()) {
            return LoginResult.mfaRequired(mfaService.start(MfaPurpose.LOGIN, user));
        }
        return issueToken(username);
    }

    /** 第二步：驗證 OTP，通過後發 JWT。 */
    public LoginResult verifyOtp(String mfaToken, String otpCode) {
        String username = mfaService.verify(MfaPurpose.LOGIN, mfaToken, otpCode);
        return issueToken(username);
    }

    public MfaChallenge resendOtp(String mfaToken) {
        return mfaService.resend(MfaPurpose.LOGIN, mfaToken);
    }

    private LoginResult issueToken(String username) {
        return LoginResult.authenticated(jwtService.generateToken(username), username, jwtService.expireSeconds());
    }

    public record LoginResult(String token, String username, Long expiresIn, MfaChallenge mfa) {

        static LoginResult authenticated(String token, String username, long expiresIn) {
            return new LoginResult(token, username, expiresIn, null);
        }

        static LoginResult mfaRequired(MfaChallenge challenge) {
            return new LoginResult(null, null, null, challenge);
        }

        public boolean isMfaRequired() {
            return mfa != null;
        }
    }
}
