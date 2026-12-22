package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.entity.secondary.EserviceAdmParamPo;
import com.twfhclife.autoreport.repository.jpa.secondary.EserviceAdmParamRepository;
import com.twfhclife.autoreport.service.auth.login.LoginRule;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.Calendar;
import java.util.Date;

/**
 * 依 ESERVICE_ADM 參數判斷的規則共用邏輯。參數未設定或格式錯誤時視為不限制。
 */
@Slf4j
abstract class AbstractParamRule implements LoginRule {

    protected static final String SYSTEM_ID = "eservice_jd";

    private final EserviceAdmParamRepository paramRepository;

    protected AbstractParamRule(EserviceAdmParamRepository paramRepository) {
        this.paramRepository = paramRepository;
    }

    protected EserviceAdmParamPo param(String code) {
        return paramRepository.getParameterByCode(SYSTEM_ID, code);
    }

    protected Integer intParam(EserviceAdmParamPo param) {
        if (param == null || StringUtils.isBlank(param.getParameterValue())) {
            return null;
        }
        try {
            return Integer.parseInt(param.getParameterValue().trim());
        } catch (NumberFormatException e) {
            log.warn("參數格式錯誤：{}={}", param.getParameterName(), param.getParameterValue());
            return null;
        }
    }

    /** base + days 是否仍在現在之後。 */
    protected static boolean notElapsed(Date base, int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(base);
        calendar.add(Calendar.DAY_OF_YEAR, days);
        return calendar.getTimeInMillis() > System.currentTimeMillis();
    }
}
