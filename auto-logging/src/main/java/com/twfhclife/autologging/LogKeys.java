package com.twfhclife.autologging;

/**
 * 全系統共用的 MDC key。JSON log 會把 MDC 原樣輸出成欄位，名稱固定後 ELK 才能跨服務查詢，不要各模組自訂。
 */
public final class LogKeys {

    /** 單次請求／單筆訊息的追蹤碼。 */
    public static final String TRACE_ID = "traceId";
    /** 來源業務代碼，例如 MISF_LOGIN。 */
    public static final String BIZ_NAME = "bizName";
    /** 操作者帳號（auto-report-backend 已登入的使用者）。 */
    public static final String ACCOUNT = "account";
    /** auto-collecting 的 log 來源名稱（app.collect.sources[].name）。 */
    public static final String SOURCE = "source";
    /** 業務 log 的唯一 id（Kafka 訊息去重用的 id）。 */
    public static final String LOG_ID = "logId";

    /** 跨服務傳遞追蹤碼的 HTTP 標頭。 */
    public static final String TRACE_HEADER = "X-Trace-Id";

    private LogKeys() {
    }
}
