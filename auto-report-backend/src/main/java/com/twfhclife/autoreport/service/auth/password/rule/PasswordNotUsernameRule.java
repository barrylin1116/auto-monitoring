package com.twfhclife.autoreport.service.auth.password.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.password.PasswordChange;
import com.twfhclife.autoreport.service.auth.password.PasswordRule;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 新密碼不可與帳號相同（不分大小寫）。 */
@Component
@Order(500)
public class PasswordNotUsernameRule implements PasswordRule {

    @Override
    public boolean isSatisfiedBy(PasswordChange change) {
        return !change.newPassword().equalsIgnoreCase(change.username());
    }

    @Override
    public LoginBizException violation(PasswordChange change) {
        return new LoginBizException(HttpStatus.BAD_REQUEST, CODE, "新密碼不可與帳號相同");
    }
}
