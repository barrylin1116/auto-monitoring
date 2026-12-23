package com.twfhclife.autoreport.service.auth.password.rule;

import com.twfhclife.autoreport.config.AuthProperties;
import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.password.PasswordChange;
import com.twfhclife.autoreport.service.auth.password.PasswordRule;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 新密碼長度至少 {@code app.auth.password-reset.min-length}（預設 8，同 MISAPI）。 */
@Component
@Order(300)
@RequiredArgsConstructor
public class PasswordLengthRule implements PasswordRule {

    private final AuthProperties authProperties;

    @Override
    public boolean isSatisfiedBy(PasswordChange change) {
        return change.newPassword().length() >= minLength();
    }

    @Override
    public LoginBizException violation(PasswordChange change) {
        return new LoginBizException(HttpStatus.BAD_REQUEST, CODE, "新密碼長度至少 " + minLength() + " 碼");
    }

    private int minLength() {
        return authProperties.getPasswordReset().getMinLength();
    }
}
