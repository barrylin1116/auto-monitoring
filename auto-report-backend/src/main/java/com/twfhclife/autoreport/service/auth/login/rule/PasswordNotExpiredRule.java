package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.entity.secondary.EserviceAdmParamPo;
import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.repository.jpa.secondary.EserviceAdmParamRepository;
import com.twfhclife.autoreport.service.auth.login.LoginContext;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 距離上次變更密碼不可超過 LAST_CHANGE_PASSWORD_DAY 天。 */
@Component
@Order(600)
public class PasswordNotExpiredRule extends AbstractParamRule {

    private static final String PARAM_CODE = "LAST_CHANGE_PASSWORD_DAY";

    public PasswordNotExpiredRule(EserviceAdmParamRepository paramRepository) {
        super(paramRepository);
    }

    @Override
    public boolean isSatisfiedBy(LoginContext context) {
        Integer days = intParam(param(PARAM_CODE));
        if (days == null || context.user().getLastChangPasswordDate() == null) {
            return true;
        }
        return notElapsed(context.user().getLastChangPasswordDate(), days);
    }

    @Override
    public LoginBizException violation(LoginContext context) {
        EserviceAdmParamPo param = param(PARAM_CODE);
        String message = param != null && param.getParameterName() != null ? param.getParameterName() : "密碼已逾期，請變更密碼";
        return new LoginBizException(HttpStatus.FORBIDDEN, "LOGIN_PASSWORD_EXPIRED", message);
    }
}
