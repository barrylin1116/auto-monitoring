package com.twfhclife.autoreport.service.auth.login;

import com.twfhclife.autoreport.service.auth.policy.RuleChain;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 依 {@code @Order} 順序套用所有 {@link LoginRule}，遇到第一個不符合的規則就拋出錯誤。
 */
@Component
public class LoginPolicy {

    private final RuleChain<LoginContext> chain;

    public LoginPolicy(List<LoginRule> rules) {
        this.chain = new RuleChain<>("[Login]", rules);
    }

    public void check(LoginContext context) {
        chain.check(context, context.username());
    }
}
