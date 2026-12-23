package com.twfhclife.autoreport.service.auth.password.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.password.PasswordChange;
import com.twfhclife.autoreport.service.auth.password.PasswordRule;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/** 新密碼須同時包含大寫、小寫英文字母、數字與符號（同 MISAPI）。 */
@Component
@Order(400)
public class PasswordComplexityRule implements PasswordRule {

    private static final Pattern COMPLEXITY = Pattern.compile(
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?]).+$");

    @Override
    public boolean isSatisfiedBy(PasswordChange change) {
        return COMPLEXITY.matcher(change.newPassword()).matches();
    }

    @Override
    public LoginBizException violation(PasswordChange change) {
        return new LoginBizException(HttpStatus.BAD_REQUEST, CODE, "新密碼須包含大寫、小寫英文字母、數字及符號");
    }
}
