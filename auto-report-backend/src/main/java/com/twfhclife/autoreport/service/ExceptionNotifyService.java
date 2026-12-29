package com.twfhclife.autoreport.service;

import com.twfhclife.autologging.LogMasker;
import com.twfhclife.autonotify.service.SmsMailService;
import com.twfhclife.autoreport.model.ConfigDictionary;
import com.twfhclife.autoreport.model.ExceptionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
    private final ConfigDictionaryService configDictionaryService;

    /**
     * @param autoProcessed  處理方式（LOCK_ACCOUNT／DISABLE_ACCOUNT／ENABLE_ACCOUNT／其他）
     * @param accountApplied 帳號狀態 API 是否實際成功；帳號動作失敗時，通知顯示 API 異常、請手動處理
     */
    public void notifyProcessed(ExceptionEvent event, String autoProcessed, boolean accountApplied) {
        Map<String, List<ConfigDictionary>> groups = dictionaryGroups();
        Map<String, String> dictionary = valuesOf(groups, NOTIFY_MSG_TYPE);

        String subject = dictionary.get("mailSubject");
        String mailTemplate = dictionary.get("mailTemplate");
        String smsTemplate = dictionary.get("smsTemplate");
        String mailFrom = resolveMailFrom(dictionary);
        List<String> mailTo = resolveRecipients(dictionary, "mailSender", event.getSystemType());
        List<String> smsTo = resolveRecipients(dictionary, "smsSender", event.getSystemType());

        try {
            if (subject == null || subject.isBlank()) {
                log.info("未設定 mailSubject，不寄送 Mail. eventNo={}, from={}, to={}",
                        event.getEventNo(), mailFrom, LogMasker.maskRecipients(mailTo));
            } else if (mailTemplate == null || mailTemplate.isBlank()) {
                log.info("未設定 mailTemplate，不寄送 Mail. eventNo={}, from={}, to={}, subject={}",
                        event.getEventNo(), mailFrom, LogMasker.maskRecipients(mailTo), subject);
            } else {
                String mailContent = render(mailTemplate, variables(event, autoProcessed, accountApplied, true, groups));
                // 內容含帳號等事件明細，只在 DEBUG 輸出摘要
                log.info("寄送異常通知 Mail. eventNo={}, from={}, to={}, subject={}",
                        event.getEventNo(), mailFrom, LogMasker.maskRecipients(mailTo), subject);
                log.debug("異常通知 Mail 內容摘要. eventNo={}, content={}", event.getEventNo(), LogMasker.summarize(mailContent));
                smsMailService.sendMail(mailFrom, mailTo, null, null, subject, mailContent);
            }

            if (smsTemplate == null || smsTemplate.isBlank()) {
                log.info("未設定 smsTemplate，不發送 SMS. eventNo={}, to={}", event.getEventNo(), LogMasker.maskRecipients(smsTo));
            } else {
                String smsContent = render(smsTemplate, variables(event, autoProcessed, accountApplied, false, groups));
                log.info("發送異常通知 SMS. eventNo={}, to={}", event.getEventNo(), LogMasker.maskRecipients(smsTo));
                log.debug("異常通知 SMS 內容摘要. eventNo={}, content={}", event.getEventNo(), LogMasker.summarize(smsContent));
                smsMailService.sendSms(smsTo, smsContent);
            }
        } catch (Exception e) {
            log.warn("發送通知失敗（不影響事件更新）: {}", e.getMessage(), e);
        }
    }

    private Map<String, List<ConfigDictionary>> dictionaryGroups() {
        try {
            return configDictionaryService.groupedByType();
        } catch (Exception e) {
            log.warn("讀取字典失敗: {}", e.getMessage());
            return Map.of();
        }
    }

    private static Map<String, String> valuesOf(Map<String, List<ConfigDictionary>> groups, String type) {
        Map<String, String> values = new HashMap<>();
        for (ConfigDictionary item : groups.getOrDefault(type, List.of())) {
            if (item.getCode() != null && item.getLabel() != null) {
                values.putIfAbsent(item.getCode(), item.getLabel());
            }
        }
        return values;
    }

    private static String labelOf(Map<String, List<ConfigDictionary>> groups, String type,
                                  String code, boolean htmlEscape) {
        if (code == null || code.isBlank()) {
            return "";
        }
        for (ConfigDictionary item : groups.getOrDefault(type, List.of())) {
            if (code.equals(item.getCode()) && item.getLabel() != null && !item.getLabel().isBlank()) {
                return text(item.getLabel(), htmlEscape);
            }
        }
        return text(code, htmlEscape);
    }

    /**
     * 依系統別取得收件者：先讀 {baseCode}_{系統別}（例如 mailSender_MISF、smsSender_ESERVICE_JD），
     * 未設定時改用共用的 {baseCode}。
     */
    private static List<String> resolveRecipients(Map<String, String> dictionary, String baseCode,
                                                  String systemType) {
        if (systemType != null && !systemType.isBlank()) {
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
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<String> recipients = new ArrayList<>();
        for (String part : value.split(",")) {
            if (!part.isBlank()) {
                recipients.add(part.trim());
            }
        }
        return recipients;
    }

    private static String resolveMailFrom(Map<String, String> dictionary) {
        String value = dictionary.get("mailFrom");
        if (value == null || value.isBlank()) {
            value = dictionary.get("mailSender");
        }
        if (value == null || value.isBlank()) {
            return null;
        }
        for (String part : value.split(",")) {
            if (!part.isBlank()) {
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
                                                 boolean accountApplied, boolean htmlEscape,
                                                 Map<String, List<ConfigDictionary>> groups) {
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
        vars.put("autoProcess", autoProcessText(actionName, accountApplied));
        vars.put("autoClose", "CLOSED".equals(event.getStatus()) ? "是" : "否");
        vars.put("eventInfo", eventInfo(event, actionName, accountApplied, htmlEscape));
        return vars;
    }

    private static String eventInfo(ExceptionEvent event, String actionName, boolean accountApplied,
                                    boolean htmlEscape) {
        String account = text(event.getAccount(), htmlEscape);
        String accountText = account.isBlank() ? "未知" : account;
        String action = actionText(actionName);
        if (isAccountAction(actionName) && !accountApplied) {
            return "自監控系統帳號" + action + "API異常，請手動" + action + "帳號：" + accountText;
        }
        return "自監控系統" + action + "帳號：" + accountText;
    }

    private static String actionText(String actionName) {
        if (actionName == null || actionName.isBlank()) {
            return "事件觸發";
        }
        return switch (actionName.trim().toUpperCase()) {
            case "LOCK_ACCOUNT" -> "鎖定";
            case "DISABLE_ACCOUNT" -> "停用";
            case "ENABLE_ACCOUNT" -> "啟用";
            default -> "事件觸發";
        };
    }

    private static boolean isAccountAction(String actionName) {
        if (actionName == null || actionName.isBlank()) {
            return false;
        }
        return switch (actionName.trim().toUpperCase()) {
            case "LOCK", "LOCK_ACCOUNT", "DISABLE", "DISABLE_ACCOUNT", "ENABLE_ACCOUNT" -> true;
            default -> false;
        };
    }

    private static String autoProcessText(String actionName, boolean accountApplied) {
        if (!isAccountAction(actionName)) {
            return "無";
        }
        return accountApplied ? accountVerb(actionName) + "帳號" : accountActionFailedText(actionName);
    }

    /** 帳號動作 API 失敗的提示文字（通知信與前端警告共用），例如「帳號停用API異常，請手動停用」；非帳號動作回傳 null。 */
    public static String accountActionFailedText(String actionName) {
        if (!isAccountAction(actionName)) {
            return null;
        }
        String action = accountVerb(actionName);
        return "帳號" + action + "API異常，請手動" + action;
    }

    private static String accountVerb(String actionName) {
        return switch (actionName.trim().toUpperCase()) {
            case "LOCK", "LOCK_ACCOUNT" -> "鎖定";
            case "DISABLE", "DISABLE_ACCOUNT" -> "停用";
            default -> "啟用";
        };
    }

    private static String formatTime(Long epochMillis) {
        if (epochMillis == null) {
            return "";
        }
        return TIME_FORMAT.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
    }

    private static String text(String value, boolean htmlEscape) {
        if (value == null) {
            return "";
        }
        return htmlEscape ? HtmlUtils.htmlEscape(value) : value;
    }
}
