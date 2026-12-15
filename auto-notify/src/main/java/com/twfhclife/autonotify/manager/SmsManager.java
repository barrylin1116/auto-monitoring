package com.twfhclife.autonotify.manager;

import com.twfhclife.autonotify.model.SmsJsonContentDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Slf4j
public class SmsManager {

    private static final DateTimeFormatter EXECUTE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    @Value("${app.sms-mail.sms.enabled:false}")
    private boolean smsIsSend;

    @Value("${app.sms-mail.sms.uri:}")
    private String smsUri;

    @Value("${app.sms-mail.sms.token:}")
    private String accessToken;

    @Value("${app.sms-mail.sms.system:auto-report}")
    private String system;

    private final RestTemplate restTemplate;

    public SmsManager(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public int doSendMessage(List<String> mobiles, String content) {
        List<String> targets = mobiles == null ? List.of() : mobiles.stream()
                .filter(mobile -> mobile != null && !mobile.isBlank())
                .map(String::trim)
                .distinct()
                .toList();

        if (targets.isEmpty()) {
            log.info("未設定簡訊收件人，不發送");
            return 200;
        }

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);

        String executeDate = LocalDateTime.now().format(EXECUTE_DATE_FORMAT);
        List<SmsJsonContentDto> data = targets.stream()
                .map(mobile -> SmsJsonContentDto.builder()
                        .content(content)
                        .mobile(mobile)
                        .realTime("R")
                        .executeDate(executeDate)
                        .build())
                .toList();
        Map<String, Object> params = new HashMap<>();
        params.put("contentList", data);
        params.put("system", system);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(params, headers);
        ResponseEntity<String> response;

        if (!smsIsSend) {
            log.info("發送開關關閉(debug 模式)，不發送簡訊");
            return 200;
        }

        try {
            response = restTemplate.exchange(smsUri, HttpMethod.POST, request, String.class);
        } catch (RestClientException e) {
            logSendError(e);
            throw new IllegalStateException("call sms service error!", e);
        }

        log.info("call sms api: {}, status: {}, 回應摘要: {}", smsUri,
                response.getStatusCodeValue(), summarize(response.getBody()));
        return response.getStatusCodeValue();
    }

    private void logSendError(RestClientException e) {
        if (e instanceof HttpStatusCodeException) {
            HttpStatusCodeException he = (HttpStatusCodeException) e;
            log.error("Send Sms Error. status: {}, 回應摘要: {}",
                    he.getRawStatusCode(), summarize(he.getResponseBodyAsString()));
        } else {
            log.error("Send Sms Error", e);
        }
    }

    private static String summarize(String text) {
        if (text == null) {
            return "null";
        }
        String masked = text
                .replaceAll("(?i)[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "****")
                .replaceAll("\\d{6,}", "****");
        return masked.length() <= 300 ? masked : masked.substring(0, 300) + "...";
    }
}
