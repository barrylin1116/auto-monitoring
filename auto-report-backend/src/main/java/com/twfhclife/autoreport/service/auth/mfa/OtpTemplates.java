package com.twfhclife.autoreport.service.auth.mfa;

final class OtpTemplates {

    private OtpTemplates() {
    }

    /** 範本變數：{otp} 驗證碼、{minutes} 有效分鐘數。 */
    static String render(String template, String otp, long ttlSeconds) {
        long minutes = Math.max(1, ttlSeconds / 60);
        return template.replace("{otp}", otp).replace("{minutes}", String.valueOf(minutes));
    }

    static String maskMobile(String mobile) {
        String value = mobile.trim();
        if (value.length() <= 6) {
            return "*".repeat(value.length());
        }
        return value.substring(0, 4) + "*".repeat(value.length() - 7) + value.substring(value.length() - 3);
    }

    static String maskEmail(String email) {
        String value = email.trim();
        int at = value.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = value.substring(0, at);
        String shown = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return shown + "***" + value.substring(at);
    }
}
