package com.twfhclife.autodatastream.kafka;

import com.twfhclife.autologging.LogMasker;
import com.twfhclife.autologging.LogKeys;
import com.twfhclife.autologging.LogContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twfhclife.autodatastream.converter.BizDocumentConverterRegistry;
import com.twfhclife.autodatastream.handler.CommonLogRuleHandler;
import com.twfhclife.autodatastream.model.LogEntry;
import com.twfhclife.autodatastream.repository.OpenSearchLogWriter;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;


@Component
public class LogConsumerListener {

    private static final Logger log = LoggerFactory.getLogger(LogConsumerListener.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();

    private final MessageIdDeduplicator deduplicator;
    private final BizDocumentConverterRegistry converter;
    private final OpenSearchLogWriter openSearchWriter;
    private final CommonLogRuleHandler commonLogRuleHandler;

    public LogConsumerListener(MessageIdDeduplicator deduplicator,
                               BizDocumentConverterRegistry converter,
                               OpenSearchLogWriter openSearchWriter,
                               CommonLogRuleHandler commonLogRuleHandler) {
        this.deduplicator = deduplicator;
        this.converter = converter;
        this.openSearchWriter = openSearchWriter;
        this.commonLogRuleHandler = commonLogRuleHandler;
    }

    @KafkaListener(topicPattern = "${app.topics.pattern}", groupId = "${spring.kafka.consumer.group-id}")
    public void onLogMessage(@Payload String message, Acknowledgment acknowledgment) {
        // 每筆訊息一個 traceId；解析後補上 bizName／logId，規則判斷、寫入、通知的 log 都帶得到。
        // 不用 try-with-resources：它會在 catch 之前就還原 MDC，錯誤 log 反而帶不到
        LogContext ctx = LogContext.open().put(LogKeys.TRACE_ID, LogContext.newTraceId());
        try {
            LogEntry entry = OtelLogDecoder.decode(message, objectMapper);
            if (entry == null) {
                log.warn("Skipped blank/unparseable log message");
                return;
            }
            ctx.put(LogKeys.BIZ_NAME, entry.getBizName()).put(LogKeys.LOG_ID, entry.getId());
            if (deduplicator.isDuplicate(entry.getId())) {
                log.debug("Skipped duplicate log message id [{}]", entry.getId());
                return;
            }
            writeToOpenSearch(entry);
            commonLogRuleHandler.handle(entry);
        } catch (Exception e) {
            // 原始訊息含業務資料，只留遮罩後的摘要
            log.error("Failed to process log message [{}]", LogMasker.summarize(message), e);
        } finally {
            if (acknowledgment != null) {
                acknowledgment.acknowledge();
            }
            ctx.close();
        }
    }

    
    private void writeToOpenSearch(LogEntry entry) {
        if (StringUtils.isBlank(entry.getBizName())) {
            log.debug("Blank bizName, skip OpenSearch write");
            return;
        }
        try {
            openSearchWriter.write(entry.getBizName(), entry.getId(), converter.convert(entry));
        } catch (Exception e) {
            log.error("Failed to write log entry to OpenSearch index [biz_{}]",
                    entry.getBizName(), e);
        }
    }
}
