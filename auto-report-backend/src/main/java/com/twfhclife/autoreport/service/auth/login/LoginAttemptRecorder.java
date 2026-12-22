package com.twfhclife.autoreport.service.auth.login;

import com.twfhclife.autoreport.entity.primary.User;
import com.twfhclife.autoreport.service.LoginFailNotifyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 記錄帳密驗證結果：更新失敗次數、達上限時鎖定，並透過 {@link LoginFailNotifyService} 回寫外部系統。
 * （User 是唯讀 view，狀態由外部 API 更新）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginAttemptRecorder {

    /** 連續失敗達此次數即鎖定帳號（沿用原本邏輯）。 */
    static final int LOCK_THRESHOLD = 3;

    private final LoginFailNotifyService loginFailNotifyService;

    public void onSuccess(User user) {
        if (user == null) {
            return;
        }
        user.setLoginFailCount(0);
        loginFailNotifyService.notify(user);
    }

    public void onFailure(User user) {
        if (user == null) {
            return;
        }
        int updatedFailCount = (user.getLoginFailCount() != null ? user.getLoginFailCount() : 0) + 1;
        user.setLoginFailCount(updatedFailCount);
        if (updatedFailCount == LOCK_THRESHOLD) {
            user.setStatus("locked");
            log.warn("[Login-Exception] 錯誤登入達{}次，帳號執行鎖定. userId: {}", LOCK_THRESHOLD, user.getUserId());
        }
        loginFailNotifyService.notify(user);
    }

    /** 非業務規則造成的失敗（例如 Keycloak 連線異常）：不累計次數，但維持原本會通知的行為。 */
    public void onError(User user) {
        if (user != null) {
            loginFailNotifyService.notify(user);
        }
    }
}
