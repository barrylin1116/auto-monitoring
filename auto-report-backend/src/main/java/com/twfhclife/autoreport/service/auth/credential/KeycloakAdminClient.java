package com.twfhclife.autoreport.service.auth.credential;

import com.twfhclife.autologging.LogMasker;
import com.fasterxml.jackson.databind.JsonNode;
import com.twfhclife.autoreport.config.AuthProperties;
import com.twfhclife.autoreport.exception.LoginBizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Keycloak Admin REST API（查使用者、重設密碼）。管理者 token 會快取到到期前 30 秒，
 * 不必每次重設密碼都重新登入；token 被撤銷（401）時清掉快取重取一次。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.auth.keycloak", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KeycloakAdminClient {

    private static final long EXPIRY_MARGIN_MILLIS = 30_000;

    public enum ResetResult { SUCCESS, PASSWORD_HISTORY, POLICY_VIOLATION, FAILED }

    private record CachedToken(String value, long expiresAtMillis) {

        boolean valid() {
            return System.currentTimeMillis() < expiresAtMillis;
        }
    }

    private final AuthProperties authProperties;
    private final RestTemplate restTemplate;

    private volatile CachedToken cachedToken;

    /** 以帳號找 Keycloak 使用者 id（Keycloak 的 username 搜尋是模糊比對，這裡再做一次完全比對）。 */
    public Optional<String> findUserId(String username) {
        AuthProperties.Keycloak keycloak = authProperties.getKeycloak();
        String url = UriComponentsBuilder.fromHttpUrl(keycloak.getBaseUrl())
                .path("/admin/realms/{realm}/users")
                .queryParam("username", username)
                .buildAndExpand(keycloak.getRealm())
                .toUriString();
        JsonNode users = withAdminToken(() -> restTemplate.exchange(url, HttpMethod.GET,
                new HttpEntity<>(bearer()), JsonNode.class).getBody());
        if (users == null || !users.isArray()) {
            return Optional.empty();
        }
        for (JsonNode user : users) {
            if (username.equalsIgnoreCase(user.path("username").asText())) {
                return Optional.of(user.path("id").asText());
            }
        }
        return Optional.empty();
    }

    public ResetResult resetPassword(String keycloakUserId, String newPassword) {
        AuthProperties.Keycloak keycloak = authProperties.getKeycloak();
        String url = UriComponentsBuilder.fromHttpUrl(keycloak.getBaseUrl())
                .path("/admin/realms/{realm}/users/{id}/reset-password")
                .buildAndExpand(keycloak.getRealm(), keycloakUserId)
                .toUriString();
        Map<String, Object> body = Map.of("type", "password", "temporary", false, "value", newPassword);
        try {
            withAdminToken(() -> restTemplate.exchange(url, HttpMethod.PUT,
                    new HttpEntity<>(body, bearer()), Void.class));
            return ResetResult.SUCCESS;
        } catch (HttpClientErrorException.BadRequest e) {
            String response = e.getResponseBodyAsString();
            log.warn("[ForgotPassword] Keycloak 拒絕新密碼: {}", LogMasker.summarize(response));
            return response.contains("invalidPasswordHistory") ? ResetResult.PASSWORD_HISTORY : ResetResult.POLICY_VIOLATION;
        } catch (HttpClientErrorException e) {
            log.error("[ForgotPassword] Keycloak 重設密碼失敗 ({}): {}", e.getStatusCode(), LogMasker.summarize(e.getResponseBodyAsString()));
            return ResetResult.FAILED;
        }
    }

    /** 執行 Admin API；遇到 401 時清掉快取的 token 再試一次。 */
    private <T> T withAdminToken(Supplier<T> call) {
        try {
            try {
                return call.get();
            } catch (HttpClientErrorException.Unauthorized e) {
                cachedToken = null;
                return call.get();
            }
        } catch (HttpClientErrorException e) {
            throw e;
        } catch (RestClientException e) {
            log.error("[ForgotPassword] 無法連線至 Keycloak Admin API: {}", e.getMessage());
            throw new LoginBizException(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_RESET_UNAVAILABLE",
                    "無法連線至認證系統，請稍後再試");
        }
    }

    private HttpHeaders bearer() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(adminToken());
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private String adminToken() {
        CachedToken token = cachedToken;
        if (token != null && token.valid()) {
            return token.value();
        }
        synchronized (this) {
            token = cachedToken;
            if (token == null || !token.valid()) {
                token = requestAdminToken();
                cachedToken = token;
            }
            return token.value();
        }
    }

    private CachedToken requestAdminToken() {
        AuthProperties.Keycloak keycloak = authProperties.getKeycloak();
        if (!StringUtils.hasText(keycloak.getAdminUsername()) || !StringUtils.hasText(keycloak.getAdminPassword())) {
            log.error("[ForgotPassword] 未設定 Keycloak 管理帳號（app.auth.keycloak.admin-username / admin-password）");
            throw new LoginBizException(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_RESET_UNAVAILABLE",
                    "重設密碼功能尚未設定，請聯絡系統管理員");
        }
        String url = UriComponentsBuilder.fromHttpUrl(keycloak.getBaseUrl())
                .path("/realms/{realm}/protocol/openid-connect/token")
                .buildAndExpand(keycloak.getAdminRealm())
                .toUriString();

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", keycloak.getAdminClientId());
        form.add("username", keycloak.getAdminUsername());
        form.add("password", keycloak.getAdminPassword());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        try {
            JsonNode body = restTemplate.postForEntity(url, new HttpEntity<>(form, headers), JsonNode.class).getBody();
            if (body == null || !body.hasNonNull("access_token")) {
                throw new IllegalStateException("Keycloak 未回傳 access_token");
            }
            long expiresIn = body.path("expires_in").asLong(60);
            return new CachedToken(body.get("access_token").asText(),
                    System.currentTimeMillis() + expiresIn * 1000 - EXPIRY_MARGIN_MILLIS);
        } catch (HttpClientErrorException e) {
            log.error("[ForgotPassword] Keycloak 管理帳號登入失敗 ({}): {}", e.getStatusCode(), LogMasker.summarize(e.getResponseBodyAsString()));
            throw new LoginBizException(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_RESET_UNAVAILABLE",
                    "認證系統管理帳號異常，請聯絡系統管理員");
        } catch (RestClientException | IllegalStateException e) {
            log.error("[ForgotPassword] 無法取得 Keycloak 管理者 token: {}", e.getMessage());
            throw new LoginBizException(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_RESET_UNAVAILABLE",
                    "無法連線至認證系統，請稍後再試");
        }
    }
}
