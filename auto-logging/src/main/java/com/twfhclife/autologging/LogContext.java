package com.twfhclife.autologging;

import org.slf4j.MDC;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 以 try-with-resources 設定 MDC，離開區塊時還原成進入前的值，避免執行緒重複使用（Kafka、Tomcat 執行緒池）時殘留。
 *
 * <pre>{@code
 * try (LogContext ctx = LogContext.open().put(LogKeys.BIZ_NAME, bizName)) {
 *     ...
 * }
 * }</pre>
 */
public final class LogContext implements AutoCloseable {

    /** 進入前的值；null 代表原本沒有這個 key。 */
    private final Map<String, String> previous = new LinkedHashMap<>();

    private LogContext() {
    }

    public static LogContext open() {
        return new LogContext();
    }

    /** 產生新的追蹤碼（32 碼，不含連字號）。 */
    public static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 設定 MDC；value 為空白時移除該 key。 */
    public LogContext put(String key, String value) {
        if (!previous.containsKey(key)) {
            previous.put(key, MDC.get(key));
        }
        if (value == null || value.isBlank()) {
            MDC.remove(key);
        } else {
            MDC.put(key, value);
        }
        return this;
    }

    @Override
    public void close() {
        previous.forEach((key, value) -> {
            if (value == null) {
                MDC.remove(key);
            } else {
                MDC.put(key, value);
            }
        });
        previous.clear();
    }
}
