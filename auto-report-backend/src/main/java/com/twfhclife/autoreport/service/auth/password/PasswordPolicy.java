package com.twfhclife.autoreport.service.auth.password;

import com.twfhclife.autoreport.service.auth.policy.RuleChain;
import org.springframework.stereotype.Component;

import java.util.List;

/** 依 {@code @Order} 順序套用所有 {@link PasswordRule}。 */
@Component
public class PasswordPolicy {

    private final RuleChain<PasswordChange> chain;

    public PasswordPolicy(List<PasswordRule> rules) {
        this.chain = new RuleChain<>("[Password]", rules);
    }

    public void check(PasswordChange change) {
        chain.check(change, change.username());
    }
}
