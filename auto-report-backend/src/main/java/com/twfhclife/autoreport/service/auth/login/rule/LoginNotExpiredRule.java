package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.entity.secondary.EserviceAdmParamPo;
import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.repository.jpa.secondary.EserviceAdmParamRepository;
import com.twfhclife.autoreport.service.auth.login.LoginContext;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 距離上次登入不可超過 LOGIN_EXPIRE_DAY 天。 */
@Component
@Order(500)
public class LoginNotExpiredRule extends AbstractParamRule {

    private static final String PARAM_CODE = "LOGIN_EXPIRE_DAY";

    public LoginNotExpiredRule(EserviceAdmParamRepository paramRepository) {
        super(paramRepository);
    }

    @Override
    public boolean isSatisfiedBy(LoginContext context) {
        Integer days = intParam(param(PARAM_CODE));
        if (days == null || context.user().getLoginTime() == null) {
            return true;
        }
        return notElapsed(context.user().getLoginTime(), days);
    }

    @Override
    public LoginBizException violation(LoginContext context) {
        EserviceAdmParamPo param = param(PARAM_CODE);
        String message = param != null && param.getParameterName() != null ? param.getParameterName() : "帳號久未登入已失效";
        return new LoginBizException(HttpStatus.FORBIDDEN, "LOGIN_EXPIRE_DAY", message);
    }
}
