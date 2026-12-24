package com.twfhclife.autoreport.service.auth.forgot.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.forgot.ForgotPasswordContext;
import com.twfhclife.autoreport.service.auth.forgot.ForgotPasswordRule;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 帳號必須存在（訊息沿用 MISAPI 忘記密碼）。 */
@Component
@Order(100)
public class AccountRegisteredRule implements ForgotPasswordRule {

    @Override
    public boolean isSatisfiedBy(ForgotPasswordContext context) {
        return context.userExists();
    }

    @Override
    public LoginBizException violation(ForgotPasswordContext context) {
        return new LoginBizException(HttpStatus.NOT_FOUND, "FORGOT_ACCOUNT_NOT_FOUND", "您的帳號不存在或不正確！");
    }
}
