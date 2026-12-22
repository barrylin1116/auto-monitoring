package com.twfhclife.autoreport.service.auth.spec;

import java.util.Objects;

/**
 * Specification Pattern：把「是否符合某條件」封裝成可組合的物件。
 *
 * @param <T> 被檢查的對象
 */
@FunctionalInterface
public interface Specification<T> {

    boolean isSatisfiedBy(T candidate);

    default Specification<T> and(Specification<T> other) {
        Objects.requireNonNull(other);
        return candidate -> isSatisfiedBy(candidate) && other.isSatisfiedBy(candidate);
    }

    default Specification<T> or(Specification<T> other) {
        Objects.requireNonNull(other);
        return candidate -> isSatisfiedBy(candidate) || other.isSatisfiedBy(candidate);
    }

    default Specification<T> not() {
        return candidate -> !isSatisfiedBy(candidate);
    }

    static <T> Specification<T> not(Specification<T> spec) {
        return spec.not();
    }
}
