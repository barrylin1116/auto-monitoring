package com.twfhclife.autodatastream.service;

import com.twfhclife.autologging.LogMasker;
import com.twfhclife.autodatastream.model.ExceptionEvent;
import com.twfhclife.autodatastream.repository.ConfigDictionaryRepository;
import com.twfhclife.autonotify.service.SmsMailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Slf4j
@Service
@RequiredArgsConstructor
public class ExceptionNotifyService {

    private static final String NOTIFY_MSG_TYPE = "exceptionNotifyMsg";
    private static final String DICT_MATCHED_RULE = "matchedRule";
    private static final String DICT_SYSTEM_TYPE = "system_type";
    private static final String DICT_RISK_LEVEL = "riskLevel";
    private static final String DICT_EVENT_STATUS = "eventStatus";

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SmsMailService smsMailService;
    private final ConfigDictionaryRepository configDictionaryRepository;

    /**
     * @param actionName    自動處理動作（NONE／LOCK／DISABLE）
     * @param autoProcessed 帳號狀態 API 是否實際成功；動作不是 NONE 但為 false 時，通知顯示 API 異常、請手動處理
     */
    public void notifyAutoProcessed(ExceptionEvent event, String actionName, boolean autoProcessed) {
        Map<String, Map<String, String>> groups = dictionaryGroups();
        Map<String, String> dictionary = groups.getOrDefault(NOTIFY_MSG_TYPE, Map.of());

        String subject = dictionary.get("mailSubject");
        String mailTemplate = dictionary.get("mailTemplate");
        String smsTemplate = dictionary.get("smsTemplate");
        String mailFrom = resolveMailFrom(dictionary);
        List<String> mailTo = resolveRecipients(dictionary, "mailSender", event.getSystemType());
        List<String> smsTo = resolveRecipients(dictionary, "smsSender", event.getSystemType());

        try {
            if (StringUtils.isBlank(subject)) {
                log.info("未設定 mailSubject，不寄送 Mail. eventNo={}, from={}, to={}",
                        event.getEventNo(), mailFrom, LogMasker.maskRecipients(mailTo));
            } else if (StringUtils.isBlank(mailTemplate)) {
                log.info("未設定 mailTemplate，不寄送 Mail. eventNo={}, from={}, to={}, subject={}",
                        event.getEventNo(), mailFrom, LogMasker.maskRecipients(mailTo), subject);
            } else {
                String mailContent = render(mailTemplate,
                        variables(event, actionName, autoProcessed, true, groups));
                // 內容含帳號等事件明細，只在 DEBUG 輸出摘要
                log.info("寄送異常通知 Mail. eventNo={}, from={}, to={}, subject={}",
                        event.getEventNo(), mailFrom, LogMasker.maskRecipients(mailTo), subject);
                log.debug("異常通知 Mail 內容摘要. eventNo={}, content={}", event.getEventNo(), LogMasker.summarize(mailContent));
                smsMailService.sendMail(mailFrom, mailTo, null, null, subject, mailContent);
            }

            if (StringUtils.isBlank(smsTemplate)) {
                log.info("未設定 smsTemplate，不發送 SMS. eventNo={}, to={}", event.getEventNo(), LogMasker.maskRecipients(smsTo));
            } else {
                String smsContent = render(smsTemplate,
                        variables(event, actionName, autoProcessed, false, groups));
                log.info("發送異常通知 SMS. eventNo={}, to={}", event.getEventNo(), LogMasker.maskRecipients(smsTo));
                log.debug("異常通知 SMS 內容摘要. eventNo={}, content={}", event.getEventNo(), LogMasker.summarize(smsContent));
                smsMailService.sendSms(smsTo, smsContent);
            }
        } catch (Exception e) {
            log.warn("發送通知失敗（不影響事件處理）: {}", e.getMessage(), e);
        }
    }

    private Map<String, Map<String, String>> dictionaryGroups() {
        Map<String, Map<String, String>> groups = new HashMap<>();
        for (String type : List.of(NOTIFY_MSG_TYPE, DICT_MATCHED_RULE, DICT_SYSTEM_TYPE,
                DICT_RISK_LEVEL, DICT_EVENT_STATUS)) {
            try {
                groups.put(type, configDictionaryRepository.findByType(type));
            } catch (Exception e) {
                log.warn("讀取字典 {} 失敗: {}", type, e.getMessage());
                groups.put(type, Map.of());
            }
        }
        return groups;
    }

    private static String labelOf(Map<String, Map<String, String>> groups, String type,
                                  String code, boolean htmlEscape) {
        if (StringUtils.isBlank(code)) {
            return "";
        }
        String label = groups.getOrDefault(type, Map.of()).get(code);
        if (StringUtils.isBlank(label)) {
            label = code;
        }
        return text(label, htmlEscape);
    }

    /**
     * 依系統別取得收件者：先讀 {baseCode}_{系統別}（例如 mailSender_MISF、smsSender_ESERVICE_JD），
     * 未設定時改用共用的 {baseCode}。
     */
    private static List<String> resolveRecipients(Map<String, String> dictionary, String baseCode,
                                                  String systemType) {
        if (StringUtils.isNotBlank(systemType)) {
            String code = baseCode + "_" + systemType.trim().toUpperCase();
            List<String> recipients = resolveRecipients(dictionary, code);
            if (!recipients.isEmpty()) {
                return recipients;
            }
            log.info("未設定 {}，改用共用的 {}", code, baseCode);
        }
        return resolveRecipients(dictionary, baseCode);
    }

    private static List<String> resolveRecipients(Map<String, String> dictionary, String code) {
        String value = dictionary.get(code);
        if (StringUtils.isBlank(value)) {
            return List.of();
        }
        List<String> recipients = new ArrayList<>();
        for (String part : value.split(",")) {
            if (StringUtils.isNotBlank(part)) {
                recipients.add(part.trim());
            }
        }
        return recipients;
    }

    private static String resolveMailFrom(Map<String, String> dictionary) {
        String value = dictionary.get("mailFrom");
        if (StringUtils.isBlank(value)) {
            value = dictionary.get("mailSender");
        }
        if (StringUtils.isBlank(value)) {
            return null;
        }
        for (String part : value.split(",")) {
            if (StringUtils.isNotBlank(part)) {
                return part.trim();
            }
        }
        return null;
    }

    private static String render(String template, Map<String, String> variables) {
        String result = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    private static Map<String, String> variables(ExceptionEvent event, String actionName,
                                                 boolean autoProcessed, boolean htmlEscape,
                                                 Map<String, Map<String, String>> groups) {
        Map<String, String> vars = new HashMap<>();
        vars.put("eventNo", text(event.getEventNo(), htmlEscape));
        vars.put("systemType", labelOf(groups, DICT_SYSTEM_TYPE, event.getSystemType(), htmlEscape));
        vars.put("bizName", text(event.getBizName(), htmlEscape));
        vars.put("eventType", labelOf(groups, DICT_MATCHED_RULE, event.getEventType(), htmlEscape));
        vars.put("riskLevel", labelOf(groups, DICT_RISK_LEVEL, event.getRiskLevel(), htmlEscape));
        vars.put("occurredAt", formatTime(event.getOccurredAt()));
        vars.put("account", text(event.getAccount(), htmlEscape));
        vars.put("name", text(event.getName(), htmlEscape));
        vars.put("channelBranch", text(event.getChannelBranch(), htmlEscape));
        vars.put("deviceInfo", text(event.getDeviceInfo(), htmlEscape));
        vars.put("sourceIp", text(event.getSourceIp(), htmlEscape));
        vars.put("status", labelOf(groups, DICT_EVENT_STATUS, event.getStatus(), htmlEscape));
        vars.put("description", text(event.getDescription(), htmlEscape));
        vars.put("detailDescription", text(event.getDetailDescription(), htmlEscape));
        vars.put("autoProcess", autoProcessText(actionName, autoProcessed));
        vars.put("autoClose", StringUtils.equals("CLOSED", event.getStatus()) ? "是" : "否");
        vars.put("eventInfo", eventInfo(event, actionName, autoProcessed, htmlEscape));
        return vars;
    }

    private static String eventInfo(ExceptionEvent event, String actionName, boolean autoProcessed,
                                    boolean htmlEscape) {
        String account = text(event.getAccount(), htmlEscape);
        String accountText = StringUtils.isBlank(account) ? "未知" : account;
        String action = actionText(actionName);
        if (isAccountAction(actionName) && !autoProcessed) {
            return "自監控系統帳號" + action + "API異常，請手動" + action + "帳號：" + accountText;
        }
        return "自監控系統" + action + "帳號：" + accountText;
    }

    private static boolean isAccountAction(String actionName) {
        if (StringUtils.isBlank(actionName)) {
            return false;
        }
        return switch (actionName.trim().toUpperCase()) {
            case "LOCK", "LOCK_ACCOUNT", "DISABLE", "DISABLE_ACCOUNT" -> true;
            default -> false;
        };
    }

    private static String actionText(String actionName) {
        if (StringUtils.isBlank(actionName)) {
            return "事件觸發";
        }
        return switch (actionName.trim().toUpperCase()) {
            case "LOCK", "LOCK_ACCOUNT" -> "鎖定";
            case "DISABLE", "DISABLE_ACCOUNT" -> "停用";
            default -> "事件觸發";
        };
    }

    private static String autoProcessText(String actionName, boolean autoProcessed) {
        if (!isAccountAction(actionName)) {
            return "無";
        }
        String action = actionText(actionName);
        return autoProcessed
                ? action + "帳號"
                : "帳號" + action + "API異常，請手動" + action;
    }

    private static String formatTime(long epochMillis) {
        if (epochMillis <= 0) {
            return "";
        }
        return TIME_FORMAT.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
    }

    private static String text(String value, boolean htmlEscape) {
        if (StringUtils.isEmpty(value)) {
            return "";
        }
        return htmlEscape ? HtmlUtils.htmlEscape(value) : value;
    }
}
