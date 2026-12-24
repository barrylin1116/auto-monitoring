package com.twfhclife.autoreport.service.auth.password.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.password.PasswordChange;
import com.twfhclife.autoreport.service.auth.password.PasswordRule;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 新密碼必填。 */
@Component
@Order(100)
public class PasswordRequiredRule implements PasswordRule {

    @Override
    public boolean isSatisfiedBy(PasswordChange change) {
        return change.newPassword() != null && !change.newPassword().isEmpty();
    }

    @Override
    public LoginBizException violation(PasswordChange change) {
        return new LoginBizException(HttpStatus.BAD_REQUEST, CODE, "請輸入新密碼");
    }
}
