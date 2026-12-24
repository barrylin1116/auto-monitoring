package com.twfhclife.autocollecting.listener;

import com.twfhclife.autologging.LogKeys;
import com.twfhclife.autologging.LogContext;
import com.twfhclife.autocollecting.config.CollectProperties.LogSource;
import com.twfhclife.autocollecting.config.CollectProperties.PatternConfig;
import com.twfhclife.autocollecting.kafka.TopicResolver;
import com.twfhclife.autocollecting.model.LogEntry;
import com.twfhclife.autocollecting.otlp.OtelLogEmitter;
import com.twfhclife.autocollecting.otlp.OtlpJsonBuilder;
import com.twfhclife.autocollecting.parser.ConfigurableLogMapper;
import com.twfhclife.autocollecting.parser.LogLineParser;
import com.twfhclife.autocollecting.parser.LogLineParser.ParsedLog;
import com.twfhclife.autocollecting.processor.TelemetryProcessor;
import org.apache.commons.io.input.TailerListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class KafkaTailerListener extends TailerListenerAdapter {

    private static final Logger log = LoggerFactory.getLogger(KafkaTailerListener.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final TopicResolver topicResolver;
    private final String host;
    private final LogSource source;
    private final TelemetryProcessor telemetryProcessor;
    private final OtelLogEmitter otelLogEmitter;

    public KafkaTailerListener(KafkaTemplate<String, String> kafkaTemplate,
                               TopicResolver topicResolver, String host, LogSource source,
                               TelemetryProcessor telemetryProcessor,
                               OtelLogEmitter otelLogEmitter) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicResolver = topicResolver;
        this.host = host;
        this.source = source;
        this.telemetryProcessor = telemetryProcessor;
        this.otelLogEmitter = otelLogEmitter;
    }

    @Override
    public void handle(String line) {
        if (line == null || line.isEmpty()) {
            return;
        }
        // 不用 try-with-resources：它會在 catch 之前就還原 MDC，錯誤 log 反而帶不到
        LogContext ctx = LogContext.open().put(LogKeys.SOURCE, source.getName());
        try {
            ParsedLog parsed = LogLineParser.parse(line, source);
            if (parsed == null) {
                return;
            }

            LogEntry entry = new LogEntry();
            entry.setHost(host);
            entry.setSource(source.getName());
            entry.setFile(source.getPath());
            entry.setTimestamp(parsed.getRawTime());
            entry.setTimeMillis(parsed.getEpochMillis() > 0
                    ? parsed.getEpochMillis() : System.currentTimeMillis());
            entry.setLevel(parsed.getLevel() != null ? parsed.getLevel() : "UNKNOWN");
            entry.setThread(parsed.getThread() != null ? parsed.getThread() : "");
            entry.setLogger(parsed.getLogger() != null ? parsed.getLogger() : "");
            entry.setMessage(parsed.getMessage());

            // 解析 bizName：優先從 parsed 取得，若為 null 則嘗試透過 patterns 匹配
            String resolvedBizName = parsed.getBizName();
            if (resolvedBizName == null && source.getPatterns() != null) {
                for (PatternConfig pc : source.getPatterns()) {
                    if (!pc.isValid()) {
                        continue;
                    }
                    Matcher matcher = Pattern.compile(pc.getPattern()).matcher(line);
                    if (matcher.find()) {
                        resolvedBizName = pc.getBizName();
                        log.debug("bizName resolved by pattern: source={}, bizName={}",
                                source.getName(), resolvedBizName);
                        break;
                    }
                }
            }
            entry.setBizName(resolvedBizName);
            ctx.put(LogKeys.BIZ_NAME, resolvedBizName);
            if (entry.getBizName() == null) {
                log.debug("skip line without bizName: source={}, line={}", source.getName(), line);
                return;
            }

            if (!telemetryProcessor.process(entry)) {
                log.debug("skip line by telemetry processor: source={}, bizName={}",
                        source.getName(), entry.getBizName());
                return;
            }

            if (source.getBizName() != null && !source.getBizName().isBlank()) {
                entry.setBizName(source.getBizName());
                ctx.put(LogKeys.BIZ_NAME, source.getBizName());
            }

            Map<String, String> attributes;
            if (source.hasMapping()) {
                // 當 bizName 已確定時，使用原始 line 作為訊息，因為 parsed.getMessage() 已被 linePattern 截斷
                String messageForMapping = entry.getBizName() != null ? line : entry.getMessage();
                attributes = ConfigurableLogMapper.map(source, messageForMapping, entry.getBizName());
                if (attributes == null) {
                    log.debug("skip line, biz-pattern not matched: source={}, bizName={}",
                            source.getName(), entry.getBizName());
                    return;
                }
            } else {
                attributes = new LinkedHashMap<>();
            }

            String request = OtlpJsonBuilder.build(entry, attributes);
            otelLogEmitter.emit(request);
            String topic = topicResolver.resolve(entry.getBizName());
            org.springframework.util.concurrent.ListenableFuture<org.springframework.kafka.support.SendResult<String, String>> future =
                    kafkaTemplate.send(topic, source.getName(), request);

            if (future == null) {
                log.error("Failed to enqueue log from [{}] to Kafka (send returned null)",
                        source.getName());
                return;
            }

            future.addCallback(
                    result -> {
                    },
                    error -> log.error("Failed to send log from [{}] to Kafka: {}",
                            source.getName(), error.getMessage()));

        } catch (Exception e) {
            log.error("Failed to handle log line from [{}]: {}", source.getName(), e.getMessage());
        } finally {
            ctx.close();
        }
    }

    @Override
    public void fileRotated() {
        log.info("Log file rotated, resume tailing: {}", source.getPath());
    }
}
