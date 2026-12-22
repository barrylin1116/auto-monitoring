package com.twfhclife.autoreport.service.auth.credential;

import com.twfhclife.autoreport.config.AuthProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Objects;

/** 不使用 Keycloak 時，以設定檔 {@code app.auth.username/password} 驗證。 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.auth.keycloak", name = "enabled", havingValue = "false")
public class StaticCredentialVerifier implements CredentialVerifier {

    private final AuthProperties authProperties;

    @Override
    public boolean matches(String username, String password) {
        return Objects.equals(authProperties.getUsername(), username)
                && Objects.equals(authProperties.getPassword(), password);
    }
}
