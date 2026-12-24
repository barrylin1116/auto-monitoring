package com.twfhclife.autoreport.service.auth.mfa;

import com.twfhclife.autoreport.config.AuthProperties;
import com.twfhclife.autoreport.entity.primary.User;
import com.twfhclife.autoreport.exception.LoginBizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 依 {@code app.auth.mfa.channels} 的順序，挑出此帳號所有可用的發送管道（同一組驗證碼同時發送）。
 * 有實際發送的管道時只用這些；全部管道的發送開關都關閉時，才退回只寫 log 的管道（log-otp 開發環境）。
 */
@Slf4j
@Component
public class OtpSenderResolver {

    private final Map<String, OtpSender> senders;
    private final AuthProperties authProperties;

    public OtpSenderResolver(List<OtpSender> senders, AuthProperties authProperties) {
        this.senders = senders.stream().collect(Collectors.toMap(OtpSender::channel, Function.identity()));
        this.authProperties = authProperties;
    }

    public List<OtpSender> resolveAll(User user) {
        List<OtpSender> available = new ArrayList<>();
        for (String channel : authProperties.getMfa().getChannels()) {
            OtpSender sender = senders.get(channel.trim().toLowerCase());
            if (sender == null) {
                log.warn("未知的 OTP 發送管道：{}", channel);
                continue;
            }
            if (sender.supports(user) && !available.contains(sender)) {
                available.add(sender);
            }
        }
        if (available.isEmpty()) {
            throw new LoginBizException(HttpStatus.FORBIDDEN, "MFA_CHANNEL_UNAVAILABLE",
                    "帳號未設定可接收驗證碼的手機或 Email，請聯絡系統管理員");
        }
        List<OtpSender> deliverable = available.stream().filter(OtpSender::deliverable).collect(Collectors.toList());
        return deliverable.isEmpty() ? available : deliverable;
    }
}
