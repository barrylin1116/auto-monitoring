package com.twfhclife.autoreport.service.auth.forgot.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.forgot.ForgotPasswordContext;
import com.twfhclife.autoreport.service.auth.forgot.ForgotPasswordRule;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 停用的帳號不能透過忘記密碼重新啟用，必須由管理員處理。 */
@Component
@Order(200)
public class AccountNotDisabledForResetRule implements ForgotPasswordRule {

    @Override
    public boolean isSatisfiedBy(ForgotPasswordContext context) {
        return !"disabled".equalsIgnoreCase(context.user().getStatus());
    }

    @Override
    public LoginBizException violation(ForgotPasswordContext context) {
        return new LoginBizException(HttpStatus.FORBIDDEN, "FORGOT_ACCOUNT_DISABLED", "帳號已停用，請聯絡系統管理員");
    }
}
