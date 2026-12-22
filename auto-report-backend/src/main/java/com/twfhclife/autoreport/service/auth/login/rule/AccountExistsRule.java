package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.login.LoginContext;
import com.twfhclife.autoreport.service.auth.login.LoginRule;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 帳號必須存在。訊息與密碼錯誤相同，避免被用來探測帳號。 */
@Component
@Order(100)
public class AccountExistsRule implements LoginRule {

    @Override
    public boolean isSatisfiedBy(LoginContext context) {
        return UserSpecifications.exists().isSatisfiedBy(context);
    }

    @Override
    public LoginBizException violation(LoginContext context) {
        return new LoginBizException(HttpStatus.UNAUTHORIZED, "LOGIN_ACCOUNT_NOT_FOUND", "帳號或密碼錯誤");
    }
}
