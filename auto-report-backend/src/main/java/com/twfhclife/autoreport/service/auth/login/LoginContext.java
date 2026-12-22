package com.twfhclife.autoreport.service.auth.login;

import com.twfhclife.autoreport.entity.primary.User;

/**
 * 登入檢查時傳給各規則的資料。user 為 null 代表帳號不存在。
 */
public record LoginContext(String username, String password, User user) {

    public boolean userExists() {
        return user != null;
    }
}
