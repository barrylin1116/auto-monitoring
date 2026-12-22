package com.twfhclife.autoreport.service.auth.login;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 依 {@code @Order} 順序套用所有 {@link LoginRule}，遇到第一個不符合的規則就拋出錯誤。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginPolicy {

    private final List<LoginRule> rules;

    public void check(LoginContext context) {
        for (LoginRule rule : rules) {
            if (!rule.isSatisfiedBy(context)) {
                log.info("[Login] 帳號 {} 未通過規則 {}", context.username(), rule.getClass().getSimpleName());
                throw rule.violation(context);
            }
        }
    }
}
