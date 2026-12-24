package com.twfhclife.autodatastream.service;

import com.twfhclife.autodatastream.repository.ConfigDictionaryRepository;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class RuleThresholdService {

    private static final Logger log = LoggerFactory.getLogger(RuleThresholdService.class);

    private static final String DICT_TYPE = "matchedRuleThreshold";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z0-9_]+)}");

    private static final Map<String, Integer> DEFAULT_THRESHOLDS = Map.ofEntries(
            Map.entry("TOO_FREQUENT_LOGINS_COUNT", 5),
            Map.entry("TOO_FREQUENT_LOGINS_WINDOW_MINUTES", 10),
            Map.entry("TOO_MANY_DAILY_LOGINS_COUNT", 20),
            Map.entry("TOO_MANY_DAILY_CASE_DETAILS_COUNT", 50),
            Map.entry("TOO_MANY_DAILY_CASE_WITHDRAWAL_COUNT", 5),
            Map.entry("TOO_MANY_CASE_WITHDRAWAL_COUNT", 2),
            Map.entry("TOO_MANY_DAILY_CASE_QUERY_COUNT", 10),
            Map.entry("OFF_HOURS_LOGIN_START_HOUR", 22),
            Map.entry("OFF_HOURS_LOGIN_END_HOUR", 6));

    private final ConfigDictionaryRepository configDictionaryRepository;

    private volatile Map<String, Integer> thresholds = DEFAULT_THRESHOLDS;
    private volatile Map<String, String> labels = Map.of();

    public RuleThresholdService(ConfigDictionaryRepository configDictionaryRepository) {
        this.configDictionaryRepository = configDictionaryRepository;
    }

    @Scheduled(fixedDelayString = "${app.rule-threshold.refresh-interval-ms:60000}",
            initialDelayString = "${app.rule-threshold.refresh-initial-delay-ms:0}")
    public synchronized void refresh() {
        try {
            Map<String, String> values = configDictionaryRepository.findByType(DICT_TYPE);
            Map<String, Integer> loaded = new LinkedHashMap<>(DEFAULT_THRESHOLDS);
            Map<String, String> display = new LinkedHashMap<>();
            int applied = 0;
            for (Map.Entry<String, String> entry : values.entrySet()) {
                if (StringUtils.isNotBlank(entry.getValue())) {
                    display.put(entry.getKey(), entry.getValue());
                }
                Integer parsed = parse(entry.getValue());
                if (parsed == null) {
                    log.warn("忽略無效的規則門檻設定 {}={}", entry.getKey(), entry.getValue());
                    continue;
                }
                loaded.put(entry.getKey(), parsed);
                applied++;
            }
            thresholds = Map.copyOf(loaded);
            labels = Map.copyOf(display);
            log.info("已載入規則門檻設定 {} 筆", applied);
        } catch (Exception e) {
            log.warn("載入規則門檻設定失敗，沿用現有設定：{}", e.getMessage());
        }
    }

    public int threshold(String code) {
        Integer value = thresholds.get(code);
        return value == null ? 0 : value;
    }

    public int threshold(String code, int defaultValue) {
        Integer value = thresholds.get(code);
        return value == null ? defaultValue : value;
    }

    public String resolvePlaceholders(String template) {
        if (StringUtils.isEmpty(template) || template.indexOf("${") < 0) {
            return template;
        }
        Map<String, Integer> current = thresholds;
        Map<String, String> currentLabels = labels;
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String code = matcher.group(1);
            String replacement = currentLabels.get(code);
            if (StringUtils.isEmpty(replacement)) {
                Integer value = current.get(code);
                replacement = value == null ? matcher.group() : String.valueOf(value);
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static Integer parse(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
