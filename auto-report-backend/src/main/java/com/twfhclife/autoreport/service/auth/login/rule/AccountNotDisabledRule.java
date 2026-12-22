package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.login.LoginContext;
import com.twfhclife.autoreport.service.auth.login.LoginRule;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 帳號不可為停用狀態。 */
@Component
@Order(300)
public class AccountNotDisabledRule implements LoginRule {

    @Override
    public boolean isSatisfiedBy(LoginContext context) {
        return UserSpecifications.hasStatus("disabled").not().isSatisfiedBy(context);
    }

    @Override
    public LoginBizException violation(LoginContext context) {
        return new LoginBizException(HttpStatus.FORBIDDEN, "LOGIN_ACCOUNT_DISABLED", "帳號已停用");
    }
}
