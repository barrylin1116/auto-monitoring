package com.twfhclife.autologging.web;

import com.twfhclife.autologging.LogContext;
import com.twfhclife.autologging.LogKeys;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;

/**
 * 每個 HTTP 請求設定 MDC traceId：沿用上游傳入的 {@code X-Trace-Id}（格式合法時），否則產生新的；並回寫到回應標頭，
 * 前端或呼叫端回報問題時可用它查 log。
 */
public class TraceIdFilter extends HttpFilter {

    /** 只接受英數與連字號，避免外部傳入的值汙染 log（換行注入等）。 */
    private static final Pattern VALID_TRACE_ID = Pattern.compile("[A-Za-z0-9-]{8,64}");

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String incoming = request.getHeader(LogKeys.TRACE_HEADER);
        String traceId = incoming != null && VALID_TRACE_ID.matcher(incoming).matches()
                ? incoming : LogContext.newTraceId();
        response.setHeader(LogKeys.TRACE_HEADER, traceId);
        try (LogContext ignored = LogContext.open().put(LogKeys.TRACE_ID, traceId)) {
            chain.doFilter(request, response);
        }
    }
}
