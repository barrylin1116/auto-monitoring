package com.twfhclife.autoreport.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;


@Slf4j
@Service
public class AccountStatusService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final String lockUrl;
    private final String accessToken;

    public AccountStatusService(@Value("${app.misf-login.lock-url:}") String lockUrl,
                                @Value("${app.misf-login.access-token:}") String accessToken) {
        this.lockUrl = lockUrl;
        this.accessToken = accessToken;
    }

    
    public boolean apply(String account, String status) {
        if (account == null || account.isBlank()) {
            log.warn("Cannot update account status: blank account");
            return false;
        }
        if (lockUrl == null || lockUrl.isBlank()) {
            log.debug("Account status API url not configured, skip [{}] for account [{}]", status, account);
            return false;
        }
        try {
            Map<String, String> payload = new LinkedHashMap<>();
            payload.put("userId", account);
            payload.put("status", status);
            String json = objectMapper.writeValueAsString(payload);

            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(lockUrl))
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
                log.info("Updated account [{}] to status [{}] via [{}], HTTP {}",
                        account, status, lockUrl, response.statusCode());
                return true;
            }
            log.warn("Update account [{}] to status [{}] failed via [{}], HTTP {}: {}",
                    account, status, lockUrl, response.statusCode(), response.body());
            return false;
        } catch (Exception e) {
            log.error("Failed to call account status API [{}] for account [{}] ({}): {}",
                    lockUrl, account, status, e.getMessage());
            return false;
        }
    }
}
