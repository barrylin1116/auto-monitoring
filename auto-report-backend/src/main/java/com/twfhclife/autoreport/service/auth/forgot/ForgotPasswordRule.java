package com.twfhclife.autoreport.service.auth.forgot;

import com.twfhclife.autoreport.service.auth.policy.PolicyRule;

/**
 * 忘記密碼的帳號檢核規則。實作類別標上 {@code @Component} 與 {@code @Order} 即會依序被
 * {@link ForgotPasswordService} 套用。鎖定中的帳號必須能通過（忘記密碼就是用來解鎖的）。
 */
public interface ForgotPasswordRule extends PolicyRule<ForgotPasswordContext> {
}
