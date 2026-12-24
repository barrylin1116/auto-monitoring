package com.twfhclife.autoreport.service.auth.mfa;

import com.twfhclife.autoreport.entity.primary.User;

/**
 * OTP 發送管道（Strategy Pattern）。新增管道只要多一個 {@code @Component} 實作，
 * 並把 {@link #channel()} 加進 {@code app.auth.mfa.channels}。同一組驗證碼會發到所有可用的管道。
 */
public interface OtpSender {

    /** 管道代碼，對應 {@code app.auth.mfa.channels} 的值，例如 sms、mail。 */
    String channel();

    /** 此帳號能否使用本管道（例如有沒有手機／Email）。 */
    boolean supports(User user);

    /** 管道發送開關是否開啟；關閉時 {@link #send} 不會實際發送（只會在 log-otp 開啟的開發環境被選用）。 */
    boolean deliverable();

    /** 顯示給使用者看的遮罩後收件位址。 */
    String maskedTarget(User user);

    /**
     * 發送已套好驗證碼的內容（內容依 {@link MfaPurpose} 決定）。
     *
     * @return {@code true}：已交給外部管道（SMTP／簡訊平台）；{@code false}：管道發送開關關閉，未實際發送
     *         （只會發生在 log-otp 開啟的開發環境）
     * @throws RuntimeException 發送失敗
     */
    boolean send(User user, OtpMessage message);
}
