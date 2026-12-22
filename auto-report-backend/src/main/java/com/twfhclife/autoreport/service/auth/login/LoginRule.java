package com.twfhclife.autoreport.service.auth.login;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.spec.Specification;

/**
 * 登入規則：一個 Specification 加上不符合時要回傳的錯誤。
 * 實作類別標上 {@code @Component} 與 {@code @Order} 即會依序被 {@link LoginPolicy} 套用，
 * 新增規則不需要修改 AuthService。
 */
public interface LoginRule extends Specification<LoginContext> {

    /** 不符合本規則時拋出的例外。 */
    LoginBizException violation(LoginContext context);
}
