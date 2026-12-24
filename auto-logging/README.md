# auto-logging

auto-monitoring 共用的 log 模組（jar，不是獨立服務）。auto-collecting、auto-data-stream、auto-report-backend、auto-notify 都依賴 `com.twfhclife:auto-logging:1.0.0`。

改完要先在這裡 `mvn install`，再依序 install auto-notify、編譯各服務。

## 內容

| 項目 | 說明 |
|---|---|
| `com/twfhclife/autologging/logback-base.xml` | 共用 logback 設定。各模組的 `logback-spring.xml` 只 include 它，再加上模組專屬的 logger 等級 |
| `LogKeys` | MDC key 常數：`traceId`、`bizName`、`account`、`source`、`logId`。不要在各模組另外定義 key |
| `LogContext` | 用 try-with-resources 設定 MDC，離開區塊時自動還原 |
| `LogMasker` | 遮罩 Email、手機、收件人清單；`summarize()` 用來處理外部回應這類自由文字（遮罩、壓成一行、截斷） |
| `TraceIdFilter` | Servlet 應用程式會自動註冊。每個請求都設定 `traceId`：沿用 `X-Trace-Id`，沒有就產生新的，並回寫到回應標頭 |

## 各服務放進 MDC 的欄位

| 服務 | 欄位 |
|---|---|
| auto-collecting | `source`、`bizName`（每行 log） |
| auto-data-stream | `traceId`（每筆 Kafka 訊息產生一個）、`bizName`、`logId` |
| auto-report-backend | `traceId`（每個 HTTP 請求）、`account`（已登入的請求） |

## 設定（不需改程式）

可以用環境變數、`-D` 系統屬性或 Spring 屬性設定：

| 設定 | 預設 | 說明 |
|---|---|---|
| `APP_LOGGING_FORMAT`（`app.logging.format`） | `text` | 檔案的格式：`text` 或 `json`，只能小寫。值不對時服務會啟動失敗 |
| `LOG_HOME` | `logs` | log 目錄 |
| `LOG_FILE_NAME` | `spring.application.name` | 檔名（不含副檔名），封存檔也用這個名字 |
| `LOG_MAX_HISTORY` | `30` | 封存保留天數 |
| `LOG_TOTAL_SIZE_CAP` | `2GB` | 封存總容量上限 |
| `LOG_CONSOLE_THRESHOLD` | `TRACE` | console 輸出的最低等級；設成 `OFF` 就關閉 console。auto-data-stream 的 prod 預設是 `OFF` |
| `LOG_ROOT_LEVEL` | `INFO` | root logger 等級。yml 的 `logging.level.root` 會再蓋過它 |
| `LOG_TEXT_PATTERN` | 見 `logback-base.xml` 的 `LOG_TEXT_PATTERN_DEFAULT` | console 與文字檔共用的 pattern。JSON 檔不受影響 |
| `app.logging.trace-filter.enabled` | `true` | 是否註冊 `TraceIdFilter` |

### 各服務用不同的值

在服務自己的 `logback-spring.xml` 裡、include **之前**定義同名的 `<property>`。package 的 level 則在 include **之後**加 `<logger>`：

```xml
<configuration>
    <!-- 寫死：環境變數改不動 -->
    <property name="LOG_FILE_NAME" value="data-stream"/>
    <!-- 給服務自己的預設值，部署時仍可用環境變數覆寫 -->
    <property name="LOG_ROOT_LEVEL" value="${LOG_ROOT_LEVEL:-WARN}"/>
    <property name="LOG_TEXT_PATTERN" value="%d{HH:mm:ss.SSS} %-5level [%X{traceId:-}] %logger{20} - %m%n"/>

    <include resource="com/twfhclife/autologging/logback-base.xml"/>

    <logger name="org.apache.kafka" level="WARN"/>
</configuration>
```

level 的優先順序（高 → 低）：yml `logging.level.*` → 服務 xml 的 `<logger>` / `LOG_ROOT_LEVEL` → 共用預設 `INFO`。

同一台主機跑多個服務時，不要用全域環境變數設 `LOG_FILE_NAME`，否則多個服務會寫進同一個檔案。

### 輸出格式

console 一律用文字格式。檔案依 `APP_LOGGING_FORMAT` 決定：

- text：`${LOG_HOME}/${LOG_FILE_NAME}.log`
  ```
  2026-12-24 14:38:54.959  INFO [auto-report-backend] [3f2a...] [http-nio-8881-exec-1] c.t.a.service.auth.mfa.MfaService : ...
  ```
- json：`${LOG_HOME}/${LOG_FILE_NAME}.json`，一行一筆
  ```json
  {"@timestamp":"2026-12-24T14:39:55.941+08:00","message":"...","logger_name":"...","thread_name":"main","level":"INFO","traceId":"abc12345","bizName":"MISF_LOGIN","service":"auto-data-stream","env":"uat"}
  ```

## 之後接 ELK

1. 在部署環境設定 `APP_LOGGING_FORMAT=json`。
2. 用 Filebeat 收 `*.json`，不需要 grok：
   ```yaml
   filebeat.inputs:
     - type: filestream
       id: auto-monitoring
       paths: ["D:/services/auto-*/logs/*.json"]
       parsers:
         - ndjson:
             target: ""
             overwrite_keys: true
   ```
3. 在 Kibana 用 `service`、`env`、`traceId`、`bizName`、`account` 篩選。同一個請求或同一筆 Kafka 訊息，可以用 `traceId` 串起來。

## 寫 log 的規則

- 收件人、手機、外部 API 回應、原始業務訊息不要直接寫進 log，先用 `LogMasker` 處理。
- 訊息寫成一行，不要放 `\n`。換行在 ELK 裡會被拆成好幾筆，也會讓文字格式的 log 難以搜尋。
- 例外要把 `e` 當作最後一個參數傳給 logger，不要用 `printStackTrace()`。
- logstash-logback-encoder 停在 7.3，這是最後一個支援 logback 1.2（Spring Boot 2.7）的版本，不要升級。
