package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.entity.primary.User;
import com.twfhclife.autoreport.exception.LoginBizException;
import com.twfhclife.autoreport.service.auth.login.LoginContext;
import com.twfhclife.autoreport.service.auth.login.LoginRule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** 今天必須落在帳號的生效日～失效日之間。 */
@Slf4j
@Component
@Order(400)
public class AccountEffectiveRule implements LoginRule {

    private static final DateTimeFormatter API_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy/M/d");

    @Override
    public boolean isSatisfiedBy(LoginContext context) {
        User user = context.user();
        LocalDate today = LocalDate.now();
        LocalDate effective = parseApiDate(user.getEffectiveDate());
        LocalDate expiration = parseApiDate(user.getExpirationDate());
        if (effective != null && today.isBefore(effective)) {
            return false;
        }
        return expiration == null || !today.isAfter(expiration);
    }

    @Override
    public LoginBizException violation(LoginContext context) {
        return new LoginBizException(HttpStatus.FORBIDDEN, "LOGIN_ACCOUNT_EXPIRED", "此帳號已失效");
    }

    private LocalDate parseApiDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), API_DATE_FORMAT);
        } catch (DateTimeParseException e) {
            log.warn("無法解析帳號有效日期：{}", value);
            return null;
        }
    }
}
