package com.twfhclife.autodatastream.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.twfhclife.autodatastream.model.LogEntry;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
public class RuleFactCacheService {

    private static final Logger log = LoggerFactory.getLogger(RuleFactCacheService.class);
    private static final String KEY_PREFIX = "auto:data-stream:rule-facts:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Cache<String, FactBucket> localCache;
    private final long retentionMillis;
    private final int maxFactsPerBiz;

    public RuleFactCacheService(StringRedisTemplate redisTemplate,
                                @Value("${app.drools.fact-cache.retention-hours:48}") long retentionHours,
                                @Value("${app.drools.fact-cache.max-facts-per-biz:100000}") int maxFactsPerBiz,
                                @Value("${app.drools.fact-cache.caffeine-expire-minutes:1440}") long caffeineExpireMinutes,
                                @Value("${app.drools.fact-cache.caffeine-max-biz:100000}") long caffeineMaxBiz) {
        this.redisTemplate = redisTemplate;
        this.retentionMillis = TimeUnit.HOURS.toMillis(Math.max(1L, retentionHours));
        this.maxFactsPerBiz = Math.max(1, maxFactsPerBiz);
        this.localCache = Caffeine.newBuilder()
                .maximumSize(Math.max(1L, caffeineMaxBiz))
                .expireAfterAccess(Math.max(1L, caffeineExpireMinutes), TimeUnit.MINUTES)
                .build();
    }

    public synchronized List<LogEntry> load(String bizName) {
        if (StringUtils.isBlank(bizName)) {
            return List.of();
        }
        FactBucket bucket = localCache.get(bizName, this::loadFromRedis);
        if (bucket == null) {
            return List.of();
        }
        long cutoff = System.currentTimeMillis() - retentionMillis;
        Iterator<Map.Entry<String, CachedFact>> iterator = bucket.facts.entrySet().iterator();
        List<CachedFact> facts = new ArrayList<>();
        while (iterator.hasNext()) {
            CachedFact fact = iterator.next().getValue();
            if (fact.score < cutoff) {
                iterator.remove();
            } else {
                facts.add(fact);
            }
        }
        facts.sort(Comparator.comparingDouble((CachedFact fact) -> fact.score).thenComparing(fact -> fact.key));
        List<LogEntry> entries = new ArrayList<>(facts.size());
        for (CachedFact fact : facts) {
            LogEntry entry = deserialize(fact.json);
            if (entry != null) {
                entries.add(entry);
            }
        }
        return entries;
    }

    public synchronized boolean contains(String bizName, LogEntry entry) {
        if (StringUtils.isBlank(bizName) || entry == null) {
            return false;
        }
        FactBucket bucket = localCache.get(bizName, this::loadFromRedis);
        if (bucket == null) {
            return false;
        }
        String key = factKey(entry);
        return StringUtils.isNotBlank(key) && bucket.facts.containsKey(key);
    }

    public synchronized void append(String bizName, LogEntry entry) {
        if (StringUtils.isBlank(bizName) || entry == null) {
            return;
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(entry);
        } catch (Exception e) {
            log.warn("Failed to serialize rule fact for bizName {}, entry id {}: {}",
                    bizName, entry.getId(), e.getMessage());
            return;
        }
        long now = System.currentTimeMillis();
        String key = factKey(entry, json);
        FactBucket bucket = localCache.get(bizName, this::loadFromRedis);
        if (bucket == null) {
            bucket = new FactBucket();
            localCache.put(bizName, bucket);
        }
        bucket.facts.put(key, new CachedFact(key, json, now));
        trimLocalBucket(bucket);

        String redisKey = redisKey(bizName);
        try {
            ZSetOperations<String, String> zSet = redisTemplate.opsForZSet();
            zSet.add(redisKey, json, now);
            long cutoff = now - retentionMillis;
            zSet.removeRangeByScore(redisKey, Double.NEGATIVE_INFINITY, cutoff);
            Long size = zSet.zCard(redisKey);
            if (size != null && size > maxFactsPerBiz) {
                zSet.removeRange(redisKey, 0, size - maxFactsPerBiz - 1);
            }
            redisTemplate.expire(redisKey, Duration.ofMillis(retentionMillis));
        } catch (Exception e) {
            log.warn("Failed to persist rule fact to Redis for bizName {}, entry id {}: {}",
                    bizName, entry.getId(), e.getMessage());
        }
    }

    public synchronized void clear(String bizName) {
        if (StringUtils.isBlank(bizName)) {
            return;
        }
        localCache.invalidate(bizName);
        try {
            redisTemplate.delete(redisKey(bizName));
        } catch (Exception e) {
            log.warn("Failed to clear rule fact cache in Redis for bizName {}: {}", bizName, e.getMessage());
        }
    }

    private FactBucket loadFromRedis(String bizName) {
        FactBucket bucket = new FactBucket();
        try {
            Set<ZSetOperations.TypedTuple<String>> members =
                    redisTemplate.opsForZSet().rangeWithScores(redisKey(bizName), 0, -1);
            if (members == null || members.isEmpty()) {
                return bucket;
            }
            long cutoff = System.currentTimeMillis() - retentionMillis;
            int skipped = 0;
            for (ZSetOperations.TypedTuple<String> member : members) {
                String json = member.getValue();
                Double score = member.getScore();
                if (StringUtils.isBlank(json) || score == null) {
                    skipped++;
                    continue;
                }
                if (score.longValue() < cutoff) {
                    skipped++;
                    continue;
                }
                LogEntry entry = deserialize(json);
                if (entry == null) {
                    skipped++;
                    continue;
                }
                String key = factKey(entry, json);
                bucket.facts.put(key, new CachedFact(key, json, score.longValue()));
            }
            trimLocalBucket(bucket);
            log.info("Loaded {} cached rule facts from Redis for bizName {}", bucket.facts.size(), bizName);
            if (skipped > 0) {
                log.debug("Skipped {} invalid or expired rule facts from Redis for bizName {}", skipped, bizName);
            }
        } catch (Exception e) {
            log.warn("Failed to load rule facts from Redis for bizName {}: {}", bizName, e.getMessage());
            return null;
        }
        return bucket;
    }

    private void trimLocalBucket(FactBucket bucket) {
        while (bucket.facts.size() > maxFactsPerBiz) {
            Iterator<Map.Entry<String, CachedFact>> iterator = bucket.facts.entrySet().iterator();
            if (!iterator.hasNext()) {
                return;
            }
            iterator.next();
            iterator.remove();
        }
    }

    private String factKey(LogEntry entry) {
        String id = entry.getId();
        if (StringUtils.isNotBlank(id)) {
            return "id:" + id;
        }
        try {
            String json = objectMapper.writeValueAsString(entry);
            return factKey(entry, json);
        } catch (Exception e) {
            return null;
        }
    }

    private String factKey(LogEntry entry, String json) {
        String id = entry.getId();
        if (StringUtils.isNotBlank(id)) {
            return "id:" + id;
        }
        return "json:" + json;
    }

    private LogEntry deserialize(String json) {
        try {
            return objectMapper.readValue(json, LogEntry.class);
        } catch (Exception e) {
            log.debug("Skipped invalid cached rule fact: {}", e.getMessage());
            return null;
        }
    }

    private static String redisKey(String bizName) {
        return KEY_PREFIX + bizName;
    }

    private static final class FactBucket {
        private final Map<String, CachedFact> facts = new LinkedHashMap<>();
    }

    private static final class CachedFact {
        private final String key;
        private final String json;
        private final long score;

        private CachedFact(String key, String json, long score) {
            this.key = key;
            this.json = json;
            this.score = score;
        }
    }
}
