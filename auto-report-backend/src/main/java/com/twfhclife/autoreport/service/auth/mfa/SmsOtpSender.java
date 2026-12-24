package com.twfhclife.autoreport.service.auth.mfa;

import com.twfhclife.autonotify.service.SmsMailService;
import com.twfhclife.autoreport.config.AuthProperties;
import com.twfhclife.autoreport.entity.primary.User;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/** 以簡訊發送 OTP（收件者：帳號的 MOBILE）。 */
@Component
public class SmsOtpSender implements OtpSender {

    private final SmsMailService smsMailService;
    private final AuthProperties authProperties;
    private final boolean channelEnabled;

    public SmsOtpSender(SmsMailService smsMailService, AuthProperties authProperties,
                        @Value("${app.sms-mail.sms.enabled:false}") boolean channelEnabled) {
        this.smsMailService = smsMailService;
        this.authProperties = authProperties;
        this.channelEnabled = channelEnabled;
    }

    @Override
    public String channel() {
        return "sms";
    }

    @Override
    public boolean supports(User user) {
        // 管道未開啟時 auto-notify 會直接略過不送，因此視為不可用（log-otp 開啟的開發環境除外）
        return (channelEnabled || authProperties.getMfa().isLogOtp())
                && StringUtils.isNotBlank(user.getMobile());
    }

    @Override
    public boolean deliverable() {
        return channelEnabled;
    }

    @Override
    public String maskedTarget(User user) {
        return OtpTemplates.maskMobile(user.getMobile());
    }

    @Override
    public boolean send(User user, OtpMessage message) {
        if (!channelEnabled) {
            return false;
        }
        // 4xx／5xx 由 RestTemplate 拋例外；這裡再擋其他非 2xx（例如 3xx）
        int status = smsMailService.sendSms(List.of(user.getMobile().trim()), message.smsContent());
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("簡訊 API 回應 HTTP " + status);
        }
        return true;
    }
}
