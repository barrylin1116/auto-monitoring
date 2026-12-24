package com.twfhclife.autodatastream.service;

import com.twfhclife.autodatastream.model.LogEntry;
import org.apache.commons.lang3.StringUtils;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LogRuleService {

    private static final Logger log = LoggerFactory.getLogger(LogRuleService.class);

    private static final long RESET_IDLE_MILLIS = 24 * 60 * 60 * 1000L;

    private final KieContainer kieContainer;
    private final Map<String, String> bizSessionNames;
    private final TimeCheckerService timeCheckerService;
    private final RuleFactCacheService ruleFactCacheService;
    private final RuleThresholdService ruleThresholdService;
    private final Map<String, KieSession> ruleSessions = new ConcurrentHashMap<>();
    private final Map<String, Long> lastEventReceiveMillis = new ConcurrentHashMap<>();

    public LogRuleService(Map<String, KieSession> ruleSessions,
                          TimeCheckerService timeCheckerService) {
        this.kieContainer = null;
        this.bizSessionNames = Collections.emptyMap();
        this.timeCheckerService = timeCheckerService;
        this.ruleFactCacheService = null;
        this.ruleThresholdService = null;
        this.ruleSessions.putAll(ruleSessions);

        ruleSessions.values().forEach(s -> applyGlobals(s, null));
    }

    @Autowired
    public LogRuleService(KieContainer kieContainer,
                          Map<String, String> bizSessionNames,
                          TimeCheckerService timeCheckerService,
                          RuleFactCacheService ruleFactCacheService,
                          RuleThresholdService ruleThresholdService) {
        this.kieContainer = kieContainer;
        this.bizSessionNames = new HashMap<>(bizSessionNames);
        this.timeCheckerService = timeCheckerService;
        this.ruleFactCacheService = ruleFactCacheService;
        this.ruleThresholdService = ruleThresholdService;
    }

    public synchronized LogEntry evaluate(LogEntry entry) {
        return evaluate(entry, null);
    }

    
    public synchronized LogEntry evaluate(LogEntry entry, Collection<String> allowedRuleNames) {
        String bizName = entry.getBizName();
        if (StringUtils.isBlank(bizName) || !isRegistered(bizName)) {
            log.debug("No rule session registered for bizName [{}], skip evaluation", bizName);
            return entry;
        }

        long now = System.currentTimeMillis();
        if (isIdle(bizName, now)) {
            log.info("bizName [{}] idle for more than 15 minutes, resetting rule session", bizName);
            disposeSession(bizName);
            if (ruleFactCacheService != null) {
                ruleFactCacheService.clear(bizName);
            }
        }

        KieSession session = getOrCreateSession(bizName);
        if (session == null) {
            log.warn("Unable to obtain rule session for bizName [{}], skip evaluation", bizName);
            return entry;
        }

        lastEventReceiveMillis.put(bizName, now);
        if (ruleFactCacheService != null && ruleFactCacheService.contains(bizName, entry)) {
            log.info("Skipped duplicate cached log entry {} for bizName {}", entry.getId(), bizName);
            return entry;
        }

        session.insert(entry);
        if (ruleFactCacheService != null) {
            ruleFactCacheService.append(bizName, entry);
        }
        if (allowedRuleNames == null || allowedRuleNames.isEmpty()) {
            session.fireAllRules();
        } else {
            session.fireAllRules(match -> allowedRuleNames.contains(match.getRule().getName()));
        }
        return entry;
    }

    private boolean isRegistered(String bizName) {
        return bizSessionNames.containsKey(bizName) || ruleSessions.containsKey(bizName);
    }

    private boolean isIdle(String bizName, long now) {
        Long last = lastEventReceiveMillis.get(bizName);
        return last != null && now - last > RESET_IDLE_MILLIS;
    }

    private void disposeSession(String bizName) {
        KieSession session = ruleSessions.remove(bizName);
        if (session != null) {
            try {
                session.dispose();
            } catch (Exception e) {
                log.warn("Failed to dispose rule session for bizName [{}]", bizName, e);
            }
        }
    }

    private KieSession getOrCreateSession(String bizName) {
        KieSession session = ruleSessions.get(bizName);
        if (session != null) {
            return session;
        }
        String sessionName = bizSessionNames.get(bizName);
        if (StringUtils.isBlank(sessionName) || kieContainer == null) {
            return null;
        }
        KieSession created = kieContainer.newKieSession(sessionName);
        applyGlobals(created, bizName);
        if (ruleFactCacheService != null) {
            List<LogEntry> cachedFacts = ruleFactCacheService.load(bizName);
            for (LogEntry fact : cachedFacts) {
                created.insert(fact);
            }
            if (!cachedFacts.isEmpty()) {
                log.info("Restored {} cached rule facts for bizName {}", cachedFacts.size(), bizName);
            }
        }
        ruleSessions.put(bizName, created);
        return created;
    }

    private void applyGlobals(KieSession session, String bizName) {
        if (timeCheckerService != null) {
            session.setGlobal("timeCheckerService", timeCheckerService);
        }
        if (ruleThresholdService != null) {
            session.setGlobal("ruleThresholdService", ruleThresholdService);
        }
        String prefix = computeSystemPrefix(bizName);
        if (StringUtils.isNotBlank(prefix)) {
            session.setGlobal("systemPrefix", prefix);
        }
    }

    
    private String computeSystemPrefix(String bizName) {
        if (StringUtils.isBlank(bizName)) {
            return null;
        }
        int last = bizName.lastIndexOf('_');
        if (last < 0) {
            return bizName.toLowerCase() + ".";
        }
        return bizName.substring(0, last).toLowerCase() + "." + bizName.substring(last + 1).toLowerCase() + ".";
    }
}
