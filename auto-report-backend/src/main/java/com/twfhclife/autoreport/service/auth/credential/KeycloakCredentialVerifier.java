package com.twfhclife.autoreport.service.auth.credential;

import com.twfhclife.autoreport.service.KeycloakService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** 透過 Keycloak 驗證帳密。 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.auth.keycloak", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KeycloakCredentialVerifier implements CredentialVerifier {

    private final KeycloakService keycloakService;

    @Override
    public boolean matches(String username, String password) {
        try {
            keycloakService.authenticate(username, password);
            return true;
        } catch (ResponseStatusException ex) {
            if (ex.getStatus().is4xxClientError()) {
                return false;
            }
            throw ex;
        }
    }
}
