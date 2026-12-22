package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.credential.CredentialVerifier;
import com.twfhclife.autoreport.service.auth.login.LoginContext;
import com.twfhclife.autoreport.service.auth.login.LoginRule;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 帳號密碼必須正確。驗證方式由 {@link CredentialVerifier} 決定（Keycloak 或設定檔帳密）。 */
@Component
@Order(1000)
@RequiredArgsConstructor
public class CredentialsMatchRule implements LoginRule {

    private final CredentialVerifier credentialVerifier;

    @Override
    public boolean isSatisfiedBy(LoginContext context) {
        return credentialVerifier.matches(context.username(), context.password());
    }

    @Override
    public LoginBizException violation(LoginContext context) {
        return new LoginBizException(HttpStatus.UNAUTHORIZED, "LOGIN_BAD_CREDENTIALS", "帳號或密碼錯誤");
    }
}
