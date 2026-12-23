package com.twfhclife.autoreport.service.auth.login;

import com.twfhclife.autoreport.service.auth.policy.PolicyRule;

/**
 * 登入規則：一個 Specification 加上不符合時要回傳的錯誤。
 * 實作類別標上 {@code @Component} 與 {@code @Order} 即會依序被 {@link LoginPolicy} 套用，
 * 新增規則不需要修改 AuthService。
 */
public interface LoginRule extends PolicyRule<LoginContext> {
}
