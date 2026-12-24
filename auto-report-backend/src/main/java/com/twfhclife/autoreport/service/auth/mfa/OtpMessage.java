package com.twfhclife.autoreport.service.auth.mfa;

/**
 * 已套好驗證碼的通知內容，由 {@link MfaPurpose} 組出，各 {@link OtpSender} 取自己需要的欄位。
 *
 * @param mailSubject Email 主旨
 * @param mailContent Email 內文
 * @param smsContent  簡訊內文
 */
public record OtpMessage(String mailSubject, String mailContent, String smsContent) {
}
