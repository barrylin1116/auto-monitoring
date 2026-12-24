package com.twfhclife.autoreport.service.auth.forgot;

import com.twfhclife.autoreport.config.AuthProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

/**
 * 產生 vw_USERS_01.AES_PASSWORD（AES/CBC/PKCS5Padding，Base64），與 MISAPI AESUtil.encrypt 相同。
 * 未設定 key／iv 時回傳 empty，呼叫端保留原值並記 log。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordCipher {

    private final AuthProperties authProperties;

    public Optional<String> encrypt(String password) {
        AuthProperties.PasswordReset config = authProperties.getPasswordReset();
        if (!StringUtils.hasText(config.getAesKey()) || !StringUtils.hasText(config.getAesIv())) {
            return Optional.empty();
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(config.getAesKey().getBytes(StandardCharsets.UTF_8), "AES"),
                    new IvParameterSpec(config.getAesIv().getBytes(StandardCharsets.UTF_8)));
            byte[] encrypted = cipher.doFinal(password.getBytes(StandardCharsets.UTF_8));
            return Optional.of(Base64.getEncoder().encodeToString(encrypted));
        } catch (Exception e) {
            // 不印堆疊，避免夾帶密碼相關資訊
            log.error("[ForgotPassword] AES_PASSWORD 加密失敗：{}", e.getMessage());
            return Optional.empty();
        }
    }
}
