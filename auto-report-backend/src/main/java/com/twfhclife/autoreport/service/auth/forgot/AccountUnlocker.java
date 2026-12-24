package com.twfhclife.autoreport.service.auth.forgot;

import com.twfhclife.autoreport.config.AuthProperties;
import com.twfhclife.autoreport.entity.primary.User;
import com.twfhclife.autoreport.service.LoginFailNotifyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 重設密碼成功後解鎖帳號（同 MISAPI MemberUpdatePasswordService 忘記密碼流程）：
 * STATUS=Enabled、LOGIN_FAIL_COUNT=0、LAST_CHANG_PASSWORD_DATE／LOGIN_TIME=現在、AES_PASSWORD=新密碼加密值，
 * 再透過 updateLoginStatus 回寫（User 是唯讀 view）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountUnlocker {

    private final AuthProperties authProperties;
    private final PasswordCipher passwordCipher;
    private final LoginFailNotifyService loginStatusService;

    /** @return 外部 API 是否回寫成功 */
    public boolean unlock(User user, String newPassword) {
        Date now = new Date();
        user.setStatus(authProperties.getPasswordReset().getUnlockedStatus());
        user.setLoginFailCount(0);
        user.setLastChangPasswordDate(now);
        user.setLoginTime(now);
        passwordCipher.encrypt(newPassword).ifPresentOrElse(user::setAesPassword,
                () -> log.warn("[ForgotPassword] 未設定 AES key／iv，AES_PASSWORD 維持原值. 帳號: {}", user.getUserId()));
        return loginStatusService.update(user);
    }
}
