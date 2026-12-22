package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.repository.jpa.secondary.EserviceAdmParamRepository;
import com.twfhclife.autoreport.service.auth.login.LoginContext;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 登入失敗次數必須小於 LOGIN_FAIL_COUNT。 */
@Component
@Order(700)
public class FailCountNotExceededRule extends AbstractParamRule {

    public FailCountNotExceededRule(EserviceAdmParamRepository paramRepository) {
        super(paramRepository);
    }

    @Override
    public boolean isSatisfiedBy(LoginContext context) {
        Integer limit = intParam(param("LOGIN_FAIL_COUNT"));
        Integer failCount = context.user().getLoginFailCount();
        return limit == null || failCount == null || failCount < limit;
    }

    @Override
    public LoginBizException violation(LoginContext context) {
        return new LoginBizException(HttpStatus.FORBIDDEN, "LOGIN_FAIL_COUNT_EXCEEDED", "登錄失敗次數過多，請重設密碼！");
    }
}
