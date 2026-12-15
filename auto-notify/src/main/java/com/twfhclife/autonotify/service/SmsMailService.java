package com.twfhclife.autonotify.service;

import com.twfhclife.autonotify.manager.MailManager;
import com.twfhclife.autonotify.manager.SmsManager;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;


@Slf4j
public class SmsMailService {

    private final MailManager mailManager;
    private final SmsManager smsManager;

    public SmsMailService(MailManager mailManager, SmsManager smsManager) {
        this.mailManager = mailManager;
        this.smsManager = smsManager;
    }

    public void sendMail(String from, List<String> to, List<String> cc, List<String> bcc,
                         String title, String content) {
        List<String> recipients = normalizeRecipients(to);
        if (recipients.isEmpty()) {
            log.info("未設定 Mail 收件人，不寄送. title={}", title);
            return;
        }

        if (from == null || from.isBlank()) {
            log.info("未設定 Mail 寄件人，不寄送. title={}", title);
            return;
        }

        mailManager.sendMail(from.trim(), recipients, normalizeRecipients(cc),
                normalizeRecipients(bcc), title, content);
    }

    public int sendSms(List<String> mobiles, String content) {
        List<String> recipients = normalizeRecipients(mobiles);
        if (recipients.isEmpty()) {
            log.info("未設定簡訊收件人，不發送");
            return 200;
        }
        return smsManager.doSendMessage(recipients, content);
    }

    public static List<String> normalizeRecipients(List<String> recipients) {
        List<String> result = new ArrayList<>();
        if (recipients == null) {
            return result;
        }
        for (String recipient : recipients) {
            if (recipient != null && !recipient.isBlank()) {
                result.add(recipient.trim());
            }
        }
        return result;
    }
}
