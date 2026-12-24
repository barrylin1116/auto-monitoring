package com.twfhclife.autoreport.service.auth.policy;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 依序套用一組 {@link PolicyRule}（Chain of Responsibility），遇到第一條不符合的規則就拋出它的錯誤。
 * 規則清單由 Spring 依 {@code @Order} 排好後注入，啟動後不再變動。
 *
 * @param <C> 被檢查的資料
 */
@Slf4j
public final class RuleChain<C> {

    private final String logTag;
    private final List<? extends PolicyRule<C>> rules;

    public RuleChain(String logTag, List<? extends PolicyRule<C>> rules) {
        this.logTag = logTag;
        this.rules = List.copyOf(rules);
    }

    /**
     * @param subject 寫進 log 的識別（通常是帳號）
     */
    public void check(C context, String subject) {
        for (PolicyRule<C> rule : rules) {
            if (!rule.isSatisfiedBy(context)) {
                log.info("{} 帳號 {} 未通過規則 {}", logTag, subject, rule.getClass().getSimpleName());
                throw rule.violation(context);
            }
        }
    }
}
