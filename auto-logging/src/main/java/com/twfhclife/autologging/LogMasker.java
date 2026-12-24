package com.twfhclife.autologging;

import java.util.Collection;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * log 用的遮罩工具。寫進 log 的收件人、手機、外部 API 回應內容都要先經過這裡。
 */
public final class LogMasker {

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern LONG_DIGITS = Pattern.compile("\\d{6,}");
    private static final Pattern LINE_BREAKS = Pattern.compile("[\\r\\n\\t]+");

    /** {@link #summarize(String)} 的預設長度上限。 */
    public static final int DEFAULT_MAX_LENGTH = 300;

    private LogMasker() {
    }

    /** a****@example.com；格式不對時整段遮罩。 */
    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "";
        }
        String value = email.trim();
        int at = value.indexOf('@');
        if (at <= 0) {
            return "****";
        }
        return value.charAt(0) + "****" + value.substring(at);
    }

    /** 0912****78：保留前 4 碼與後 2 碼。 */
    public static String maskMobile(String mobile) {
        if (mobile == null || mobile.isBlank()) {
            return "";
        }
        String value = mobile.trim();
        if (value.length() <= 6) {
            return "****";
        }
        return value.substring(0, 4) + "****" + value.substring(value.length() - 2);
    }

    /** 收件人清單（Email 或手機混用皆可），逐一遮罩後以逗號串接。 */
    public static String maskRecipients(Collection<String> recipients) {
        if (recipients == null || recipients.isEmpty()) {
            return "";
        }
        return recipients.stream()
                .map(r -> r != null && r.contains("@") ? maskEmail(r) : maskMobile(r))
                .collect(Collectors.joining(","));
    }

    /** 外部回應、例外訊息等自由文字：遮罩 Email 與 6 碼以上數字，換行壓成空白，截斷到 300 字。 */
    public static String summarize(String text) {
        return summarize(text, DEFAULT_MAX_LENGTH);
    }

    public static String summarize(String text, int maxLength) {
        if (text == null) {
            return "null";
        }
        String masked = EMAIL.matcher(text).replaceAll("****");
        masked = LONG_DIGITS.matcher(masked).replaceAll("****");
        masked = LINE_BREAKS.matcher(masked).replaceAll(" ").trim();
        return masked.length() <= maxLength ? masked : masked.substring(0, maxLength) + "...(共 " + masked.length() + " 字)";
    }
}
