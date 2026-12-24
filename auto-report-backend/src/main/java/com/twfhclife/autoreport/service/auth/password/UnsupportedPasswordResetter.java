package com.twfhclife.autoreport.service.auth.password;

import com.twfhclife.autoreport.exception.LoginBizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 不使用 Keycloak（設定檔帳密）時，密碼寫在設定檔裡，無法由程式重設。 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.auth.keycloak", name = "enabled", havingValue = "false")
public class UnsupportedPasswordResetter implements PasswordResetter {

    @Override
    public void reset(String username, String newPassword) {
        log.warn("[ForgotPassword] 目前使用設定檔帳密，不支援重設密碼. 帳號: {}", username);
        throw new LoginBizException(HttpStatus.NOT_IMPLEMENTED, "PASSWORD_RESET_UNSUPPORTED",
                "目前的登入方式不支援重設密碼，請聯絡系統管理員");
    }
}
