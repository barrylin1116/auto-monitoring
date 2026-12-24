package com.twfhclife.autoreport.service;

import com.twfhclife.autologging.LogMasker;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twfhclife.autoreport.entity.primary.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;


@Slf4j
@Service
public class LoginFailNotifyService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 固定 HTTP/1.1：JDK HttpClient 預設對 http:// 送 h2c 升級，APIM（8280）收到帶 body 的升級請求會卡住到逾時
    private final HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final String url;
    private final String accessToken;

    public LoginFailNotifyService(@Value("${app.auth.login-fail.url:}") String url,
                                  @Value("${app.auth.login-fail.access-token:}") String accessToken) {
        this.url = url;
        this.accessToken = accessToken;
    }

    /** 登入成功／失敗時通知，結果只記 log。 */
    public void notify(User user) {
        update(user);
    }

    /**
     * 把帳號狀態（失敗次數、STATUS 等）回寫到外部系統。
     *
     * @return 是否回寫成功；未設定 url 時回傳 false
     */
    public boolean update(User user) {
        if (url == null || url.isBlank()) {
            log.debug("Login-fail API url not configured, skip notify");
            return false;
        }
        try {
            String json = objectMapper.writeValueAsString(user);
            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json");
            if (accessToken != null && !accessToken.isBlank()) {
                requestBuilder.header("Authorization", "Bearer " + accessToken);
            }
            HttpRequest request = requestBuilder
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("Notified login failure via [{}], HTTP {}", url, response.statusCode());
                return true;
            }
            log.warn("Login-fail API [{}] failed, HTTP {}: {}",
                    url, response.statusCode(), LogMasker.summarize(response.body()));
            return false;
        } catch (Exception e) {
            log.error("Failed to call login-fail API [{}]: {}", url, e.getMessage());
            return false;
        }
    }
}
