package com.twfhclife.autoreport.service.auth.password.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.password.PasswordChange;
import com.twfhclife.autoreport.service.auth.password.PasswordRule;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 兩次輸入的新密碼必須相同。 */
@Component
@Order(200)
public class PasswordConfirmedRule implements PasswordRule {

    @Override
    public boolean isSatisfiedBy(PasswordChange change) {
        return change.newPassword().equals(change.confirmPassword());
    }

    @Override
    public LoginBizException violation(PasswordChange change) {
        return new LoginBizException(HttpStatus.BAD_REQUEST, CODE, "兩次輸入的新密碼不一致");
    }
}
