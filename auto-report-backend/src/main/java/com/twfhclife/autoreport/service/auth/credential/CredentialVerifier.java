package com.twfhclife.autoreport.service.auth.credential;

/**
 * 帳密驗證策略（Strategy Pattern）。依 {@code app.auth.keycloak.enabled} 只會註冊其中一個實作。
 */
public interface CredentialVerifier {

    /**
     * @return 帳密是否正確；驗證服務本身異常時直接拋出例外，不視為帳密錯誤
     */
    boolean matches(String username, String password);
}
