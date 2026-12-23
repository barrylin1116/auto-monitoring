package com.twfhclife.autoreport.service.auth.password;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.credential.KeycloakAdminClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 透過 Keycloak Admin API 重設密碼（做法同 MISAPI KeycloakService.resetPwd）。 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.auth.keycloak", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KeycloakPasswordResetter implements PasswordResetter {

    private final KeycloakAdminClient adminClient;

    @Override
    public void reset(String username, String newPassword) {
        String keycloakUserId = adminClient.findUserId(username)
                .orElseThrow(() -> {
                    log.warn("[ForgotPassword] Keycloak 找不到帳號 {}", username);
                    return new LoginBizException(HttpStatus.NOT_FOUND, "PASSWORD_RESET_USER_NOT_FOUND",
                            "認證系統查無此帳號，請聯絡系統管理員");
                });

        KeycloakAdminClient.ResetResult result = adminClient.resetPassword(keycloakUserId, newPassword);
        switch (result) {
            case SUCCESS -> log.info("[ForgotPassword] Keycloak 密碼已重設. 帳號: {}", username);
            case PASSWORD_HISTORY -> throw new LoginBizException(HttpStatus.BAD_REQUEST, "PASSWORD_HISTORY",
                    "新密碼不可與最近使用過的密碼相同");
            case POLICY_VIOLATION -> throw new LoginBizException(HttpStatus.BAD_REQUEST, PasswordRule.CODE,
                    "新密碼不符合系統密碼原則");
            default -> throw new LoginBizException(HttpStatus.BAD_GATEWAY, "PASSWORD_RESET_FAILED",
                    "密碼重設失敗，請稍後再試");
        }
    }
}
