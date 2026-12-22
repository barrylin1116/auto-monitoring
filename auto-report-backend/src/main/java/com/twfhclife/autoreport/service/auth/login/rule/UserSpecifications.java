package com.twfhclife.autoreport.service.auth.login.rule;

import com.twfhclife.autoreport.service.auth.login.LoginContext;
import com.twfhclife.autoreport.service.auth.spec.Specification;

/**
 * 可重複使用的帳號條件。
 */
public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<LoginContext> exists() {
        return LoginContext::userExists;
    }

    public static Specification<LoginContext> hasStatus(String status) {
        return ctx -> ctx.userExists() && status.equalsIgnoreCase(ctx.user().getStatus());
    }
}
