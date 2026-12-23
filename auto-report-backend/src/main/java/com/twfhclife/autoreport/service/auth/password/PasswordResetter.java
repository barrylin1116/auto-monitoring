package com.twfhclife.autoreport.service.auth.password;

/**
 * 重設密碼（Strategy Pattern）。依 {@code app.auth.keycloak.enabled} 只會註冊其中一個實作，
 * 與 {@link com.twfhclife.autoreport.service.auth.credential.CredentialVerifier} 對應。
 */
public interface PasswordResetter {

    /**
     * 把帳號的密碼改成 newPassword。
     *
     * @throws com.twfhclife.autoreport.exception.LoginBizException 密碼不符合原則、帳號不存在或服務異常
     */
    void reset(String username, String newPassword);
}
