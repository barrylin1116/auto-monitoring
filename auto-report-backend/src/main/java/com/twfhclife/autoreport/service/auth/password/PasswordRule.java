package com.twfhclife.autoreport.service.auth.password;

import com.twfhclife.autoreport.service.auth.policy.PolicyRule;

/**
 * 新密碼規則。實作類別標上 {@code @Component} 與 {@code @Order} 即會依序被 {@link PasswordPolicy} 套用。
 * 規則參考 MISAPI ValidateUtil.validatePassword；Keycloak 的密碼原則（例如歷史密碼）由 Keycloak 自行檢查。
 */
public interface PasswordRule extends PolicyRule<PasswordChange> {

    String CODE = "PASSWORD_RULE_VIOLATION";
}
