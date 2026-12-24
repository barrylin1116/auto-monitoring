package com.twfhclife.autoreport.service.auth.forgot;

import com.twfhclife.autoreport.entity.primary.User;

/**
 * 忘記密碼第一步（帳號檢核）傳給各規則的資料。user 為 null 代表帳號不存在。
 */
public record ForgotPasswordContext(String username, User user) {

    public boolean userExists() {
        return user != null;
    }
}
