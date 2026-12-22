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

        /** 發送管道優先順序，取第一個帳號可用的管道（sms、mail）。 */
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
    }
}
