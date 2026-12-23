package com.twfhclife.autoreport.controller;

import com.twfhclife.autoreport.exception.LoginBizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 登入相關 API 的錯誤回應，只套用在 {@link AuthController}、{@link ForgotPasswordController}。
 * 格式沿用 JwtAuthFilter（status / error / message），另加 code 供前端判斷錯誤類型。
 */
@Slf4j
@RestControllerAdvice(assignableTypes = {AuthController.class, ForgotPasswordController.class})
public class AuthExceptionHandler {

    @ExceptionHandler(LoginBizException.class)
    public ResponseEntity<Map<String, Object>> handleLoginBiz(LoginBizException e) {
        return body(e.getStatus(), e.getCode(), e.getReason());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleStatus(ResponseStatusException e) {
        log.warn("[Login] 驗證服務異常：{}", e.getReason());
        return body(e.getStatus(), "LOGIN_SERVICE_ERROR", e.getReason() != null ? e.getReason() : "登入失敗，請稍後再試");
    }

    private ResponseEntity<Map<String, Object>> body(HttpStatus status, String code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("code", code);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
