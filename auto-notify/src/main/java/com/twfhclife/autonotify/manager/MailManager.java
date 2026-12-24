package com.twfhclife.autonotify.manager;

import com.twfhclife.autologging.LogMasker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;


@Slf4j
public class MailManager {

    private static final String EMAIL_ADDR_PATTERN =
            "(^(\"(.*?)\"|[\\S]+)[\\s]{1}[<]{1}[a-zA-Z0-9_-]+([.][a-zA-Z0-9_-]+)*@[a-zA-Z0-9_-]+([.][a-zA-Z0-9_-]+)*[>]{1}$|^[a-zA-Z0-9_-]+([.][a-zA-Z0-9_-]+)*@[a-zA-Z0-9_-]+([.][a-zA-Z0-9_-]+)*$)";

    private final String msgContentType;
    private final String attachFileContentType;
    private final String attachFileEncoding;
    private final String filenameCharset;
    private final String filenameEncoding;
    private final Session mailSession;

    @Value("${app.sms-mail.mail.enabled:false}")
    private boolean sendEnabled;

    public MailManager(
            @Value("${spring.mail.host:localhost}") String mailServerHost,
            @Value("${spring.mail.port:25}") String mailServerPort,
            @Value("${spring.mail.properties.mail.smtp.starttls.enable:false}") String starttls,
            @Value("${spring.mail.properties.mail.smtp.auth:false}") String smtpAuth,
            @Value("${spring.mail.username:}") String mailServerUserId,
            @Value("${spring.mail.password:}") String mailServerPassword,
            @Value("${spring.mail.properties.mail.smtp.connectiontimeout:10000}") String connectiontimeout,
            @Value("${spring.mail.properties.mail.smtp.timeout:10000}") String timeout,
            @Value("${spring.mail.properties.mail.smtp.writetimeout:10000}") String writetimeout,
            @Value("${app.sms-mail.mail.msg-content-type:text/html;charset=UTF-8}") String msgContentType,
            @Value("${app.sms-mail.mail.attachment.content-type:application/pdf}") String attachFileContentType,
            @Value("${app.sms-mail.mail.attachment.encoding:Base64}") String attachFileEncoding,
            @Value("${app.sms-mail.mail.filename.charset:Big5}") String filenameCharset,
            @Value("${app.sms-mail.mail.filename.encoding:B}") String filenameEncoding) {

        Properties properties = new Properties();
        properties.setProperty("mail.smtp.host", mailServerHost);
        properties.setProperty("mail.smtp.port", mailServerPort);
        properties.setProperty("mail.smtp.starttls.enable", starttls);
        properties.setProperty("mail.smtp.auth", smtpAuth);
        properties.setProperty("mail.smtp.connectiontimeout", connectiontimeout);
        properties.setProperty("mail.smtp.timeout", timeout);
        properties.setProperty("mail.smtp.writetimeout", writetimeout);

        Authenticator auth = new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(mailServerUserId, mailServerPassword);
            }
        };
        this.mailSession = Session.getInstance(properties, auth);
        this.msgContentType = msgContentType;
        this.attachFileContentType = attachFileContentType;
        this.attachFileEncoding = attachFileEncoding;
        this.filenameCharset = filenameCharset;
        this.filenameEncoding = filenameEncoding;
        log.debug("host={}, port={}, starttls={}, auth={}, msgContentType={}, attachFileContentType={}, "
                        + "attachFileEncoding={}, filenameCharset={}, filenameEncoding={}",
                mailServerHost, mailServerPort, starttls, smtpAuth, msgContentType, attachFileContentType,
                attachFileEncoding, filenameCharset, filenameEncoding);
    }

    public void sendMail(String from, List<String> sendTo, List<String> ccTo, List<String> bccTo,
                         String title, String content) {
        if (!sendEnabled) {
            log.info("發送開關關閉，不寄送 MAIL. title={}", title);
            return;
        }
        this.sendMail(from, sendTo, ccTo, bccTo, title, content, true);
    }

    public void sendMailWithAttachment(String from, List<String> sendTo, List<String> ccTo,
                                       List<String> bccTo, String title, String content,
                                       List<String> attachmentFilenames) {
        if (!sendEnabled) {
            log.info("發送開關關閉，不寄送含附件 MAIL. title={}", title);
            return;
        }
        this.sendMailWithAttachment(from, sendTo, ccTo, bccTo, title, content, attachmentFilenames, true);
    }

    public void sendMail(String from, List<String> sendTo, List<String> ccTo, List<String> bccTo,
                         String title, String content, boolean isLogEnabled) {
        if (null == sendTo) sendTo = new ArrayList<>();
        if (null == ccTo) ccTo = new ArrayList<>();
        if (null == bccTo) bccTo = new ArrayList<>();

        if (isLogEnabled) {
            log.debug("準備寄送 MAIL. title={}, from={}, to={}, cc={}, bcc={}",
                    title, from, LogMasker.maskRecipients(sendTo), LogMasker.maskRecipients(ccTo),
                    LogMasker.maskRecipients(bccTo));
        }

        if (isBlank(from)) throw new IllegalArgumentException("缺少必填參數: from");
        if (isBlank(title)) throw new IllegalArgumentException("缺少必填參數: title");
        if (isBlank(content)) throw new IllegalArgumentException("缺少必填參數: content");

        try {
            MimeMessage message = new MimeMessage(mailSession);
            this.setAddress(message, from, sendTo, ccTo, bccTo);

            message.setSubject(title);
            message.setContent(content, "text/html;charset=UTF-8");

            Transport.send(message);
            log.info("發送成功. title={}, to={}", title, LogMasker.maskRecipients(sendTo));
        } catch (MessagingException mex) {
            throw new IllegalStateException("寄送 Mail 失敗: " + mex.getMessage(), mex);
        }
    }

    public void sendMailWithAttachment(String from, List<String> sendTo, List<String> ccTo,
                                       List<String> bccTo, String title, String content,
                                       List<String> attachmentFilenames, boolean isLogEnabled) {

        if (null == attachmentFilenames || attachmentFilenames.isEmpty()) {
            this.sendMail(from, sendTo, ccTo, bccTo, title, content, isLogEnabled);
            return;
        }

        if (isLogEnabled) {
            log.debug("準備寄送含附件 MAIL. title={}, from={}, to={}, cc={}, bcc={}, attachments={}",
                    title, from, LogMasker.maskRecipients(sendTo), LogMasker.maskRecipients(ccTo),
                    LogMasker.maskRecipients(bccTo), String.join(",", attachmentFilenames));
        }

        try {
            MimeMessage message = new MimeMessage(mailSession);
            this.setAddress(message, from, sendTo, ccTo, bccTo);

            message.setSubject(title);

            Multipart multipart = new MimeMultipart();

            MimeBodyPart messageBodyPart = new MimeBodyPart();
            messageBodyPart.setContent(content, msgContentType);
            multipart.addBodyPart(messageBodyPart);

            for (String filename : attachmentFilenames) {
                File file = new File(filename);
                if (!file.isFile()) {
                    throw new IllegalArgumentException("檔案不存在:" + filename);
                }

                MimeBodyPart fileBodyPart = new MimeBodyPart();
                try {
                    fileBodyPart.attachFile(file, attachFileContentType, attachFileEncoding);
                    fileBodyPart.setFileName(file.getName());
                } catch (IOException e) {
                    throw new IllegalStateException("附加檔案失敗:" + filename, e);
                }
                multipart.addBodyPart(fileBodyPart);
            }

            message.setContent(multipart);
            Transport.send(message);
            log.info("發送成功（含附件）. title={}, attachments={}",
                    title, String.join(",", attachmentFilenames));
        } catch (MessagingException me) {
            throw new IllegalStateException("寄送 Mail 失敗: " + me.getMessage(), me);
        }
    }

    private void setAddress(MimeMessage msgSender, String from, List<String> sendTo,
                            List<String> sendCc, List<String> sendBcc) throws MessagingException {
        validateMailAddressWithMimeMessage(from);
        msgSender.setFrom(new InternetAddress(from));
        for (String to : sendTo) {
            validateMailAddressWithMimeMessage(to);
            msgSender.addRecipient(Message.RecipientType.TO, new InternetAddress(to));
        }
        for (String cc : sendCc) {
            validateMailAddressWithMimeMessage(cc);
            msgSender.addRecipient(Message.RecipientType.CC, new InternetAddress(cc));
        }
        for (String bcc : sendBcc) {
            validateMailAddressWithMimeMessage(bcc);
            msgSender.addRecipient(Message.RecipientType.BCC, new InternetAddress(bcc));
        }
    }

    private static void validateMailAddressWithMimeMessage(String emailAddress) {
        if (emailAddress == null || !emailAddress.matches(EMAIL_ADDR_PATTERN)) {
            throw new IllegalArgumentException("Mail 地址格式錯誤: " + emailAddress);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
