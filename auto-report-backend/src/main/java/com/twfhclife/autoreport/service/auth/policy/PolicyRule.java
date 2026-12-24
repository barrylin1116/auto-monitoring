package com.twfhclife.autoreport.service.auth.policy;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.spec.Specification;

/**
 * 一條檢查規則：Specification 加上不符合時要回傳的錯誤。
 * 登入（LoginRule）、忘記密碼（ForgotPasswordRule）、新密碼（PasswordRule）各自擴充這個介面，
 * 由 {@link RuleChain} 依 {@code @Order} 依序套用。
 *
 * @param <C> 被檢查的資料
 */
public interface PolicyRule<C> extends Specification<C> {

    /** 不符合本規則時拋出的例外。 */
    LoginBizException violation(C context);
}
