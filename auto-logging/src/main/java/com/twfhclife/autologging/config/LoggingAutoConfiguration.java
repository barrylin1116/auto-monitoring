package com.twfhclife.autologging.config;

import com.twfhclife.autologging.web.TraceIdFilter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 自動註冊 {@link TraceIdFilter}（只在 Servlet 應用程式）。關閉：{@code app.logging.trace-filter.enabled=false}。
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(name = "javax.servlet.Filter")
@ConditionalOnProperty(prefix = "app.logging.trace-filter", name = "enabled", matchIfMissing = true)
public class LoggingAutoConfiguration {

    @Bean
    public FilterRegistrationBean<TraceIdFilter> traceIdFilterRegistration() {
        FilterRegistrationBean<TraceIdFilter> registration = new FilterRegistrationBean<>(new TraceIdFilter());
        registration.setName("traceIdFilter");
        registration.addUrlPatterns("/*");
        // 最先執行，後面的 filter（JWT 驗證等）寫的 log 也帶得到 traceId
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
