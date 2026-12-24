package com.twfhclife.autoreport.service.auth.mfa;

import com.twfhclife.autonotify.service.SmsMailService;
import com.twfhclife.autoreport.config.AuthProperties;
import com.twfhclife.autoreport.entity.primary.User;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/** 以 Email 發送 OTP（收件者：帳號的 EMAIL；寄件人：{@code app.auth.mfa.mail-from}）。 */
@Component
public class MailOtpSender implements OtpSender {

    private final SmsMailService smsMailService;
    private final AuthProperties authProperties;
    private final boolean channelEnabled;

    public MailOtpSender(SmsMailService smsMailService, AuthProperties authProperties,
                         @Value("${app.sms-mail.mail.enabled:false}") boolean channelEnabled) {
        this.smsMailService = smsMailService;
        this.authProperties = authProperties;
        this.channelEnabled = channelEnabled;
    }

    @Override
    public String channel() {
        return "mail";
    }

    @Override
    public boolean supports(User user) {
        // 管道未開啟時 auto-notify 會直接略過不送，因此視為不可用（log-otp 開啟的開發環境除外）
        return (channelEnabled || authProperties.getMfa().isLogOtp())
                && StringUtils.isNotBlank(user.getEmail())
                && StringUtils.isNotBlank(authProperties.getMfa().getMailFrom());
    }

    @Override
    public boolean deliverable() {
        return channelEnabled;
    }

    @Override
    public String maskedTarget(User user) {
        return OtpTemplates.maskEmail(user.getEmail());
    }

    @Override
    public boolean send(User user, OtpMessage message) {
        if (!channelEnabled) {
            return false;
        }
        smsMailService.sendMail(authProperties.getMfa().getMailFrom(), List.of(user.getEmail().trim()), null, null,
                message.mailSubject(), message.mailContent());
        return true;
    }
}
