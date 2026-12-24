package com.twfhclife.autoreport.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;


@Component
@ConfigurationProperties(prefix = "app.auth")
@Data
public class AuthProperties {

    
    private String username;

    
    private String password;

    private Jwt jwt = new Jwt();

    private Captcha captcha = new Captcha();

    private Keycloak keycloak = new Keycloak();

    private LoginFail loginFail = new LoginFail();

    private Mfa mfa = new Mfa();

    private PasswordReset passwordReset = new PasswordReset();

    @Data
    public static class Jwt {

        
        private String secret;

        
        private long expireMinutes = 120;
    }

    @Data
    public static class Captcha {

        
        private int length = 4;

        
        private long ttlSeconds = 300;
    }

    @Data
    public static class Keycloak {

        
        private boolean enabled = true;

        
        private String baseUrl = "http://localhost:8080";

        
        private String realm = "auto-monitoring";

        
        private String clientId = "auto-monitoring-backend";

        
        private String clientSecret = "";

        /** 以下供忘記密碼呼叫 Admin API（重設密碼），做法同 MISAPI keycloak.admin-*。 */
        private String adminRealm = "master";

        private String adminClientId = "admin-cli";

        private String adminUsername = "";

        private String adminPassword = "";
    }

    @Data
    public static class LoginFail {

        
        private String url = "";
    }

    /** 登入雙因子（OTP）驗證設定。 */
    @Data
    public static class Mfa {

        /** 是否啟用 MFA；關閉時帳密通過即發 JWT。 */
        private boolean enabled = true;

        /** 發送管道（sms、mail）。驗證碼同時發到帳號所有可用的管道，順序決定顯示順序。 */
        private List<String> channels = new ArrayList<>(List.of("sms", "mail"));

        private int otpLength = 6;

        private long otpTtlSeconds = 300;

        /** 同一組驗證碼最多可輸入幾次。 */
        private int maxAttempts = 5;

        /** 重新發送的最短間隔秒數。 */
        private long resendIntervalSeconds = 60;

        /** 最多可重新發送幾次。 */
        private int maxResends = 3;

        /** 是否把驗證碼寫進 log（僅限開發環境，Mail／簡訊未開啟時用來測試）。 */
        private boolean logOtp = false;

        private String mailFrom = "";

        private String mailSubject = "自監控系統登入驗證碼";

        /** 範本變數：{otp}、{minutes}。 */
        private String mailTemplate = "您的自監控系統登入驗證碼為：<b>{otp}</b>，{minutes} 分鐘內有效。若非本人操作，請忽略此信件。";

        private String smsTemplate = "自監控系統登入驗證碼：{otp}，{minutes}分鐘內有效，請勿提供給他人。";

        private String forgotPasswordMailSubject = "自監控系統忘記密碼驗證碼";

        /** 範本變數：{otp}、{minutes}。 */
        private String forgotPasswordMailTemplate = "您正在申請重設自監控系統密碼，驗證碼為：<b>{otp}</b>，{minutes} 分鐘內有效。若非本人操作，請忽略此信件並通知系統管理員。";

        private String forgotPasswordSmsTemplate = "自監控系統忘記密碼驗證碼：{otp}，{minutes}分鐘內有效，請勿提供給他人。";
    }

    /** 忘記密碼（重設密碼＋解鎖）設定。 */
    @Data
    public static class PasswordReset {

        /** OTP 通過後，重設憑證的有效秒數（同 MISAPI MFA_TOKEN_TTL_SECONDS 600）。 */
        private long ticketTtlSeconds = 600;

        private int minLength = 8;

        /** 解鎖後寫回的 STATUS（同 MISAPI）。 */
        private String unlockedStatus = "Enabled";

        /** AES_PASSWORD 的 AES/CBC key 與 iv（各 16 bytes）；未設定時不更新 AES_PASSWORD。 */
        private String aesKey = "";

        private String aesIv = "";
    }
}
