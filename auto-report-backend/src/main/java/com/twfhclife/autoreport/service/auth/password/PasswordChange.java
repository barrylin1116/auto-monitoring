package com.twfhclife.autoreport.service.auth.password;

/**
 * 新密碼檢核傳給各規則的資料。
 *
 * @param username        帳號（取自重設憑證，不採信前端）
 * @param newPassword     新密碼
 * @param confirmPassword 再次輸入的新密碼
 */
public record PasswordChange(String username, String newPassword, String confirmPassword) {
}
