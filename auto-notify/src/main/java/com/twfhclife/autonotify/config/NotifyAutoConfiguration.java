package com.twfhclife.autonotify.config;

import com.twfhclife.autonotify.manager.MailManager;
import com.twfhclife.autonotify.manager.SmsManager;
import com.twfhclife.autonotify.service.SmsMailService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;


@Configuration(proxyBeanMethods = false)
@Import({MailManager.class, SmsManager.class})
public class NotifyAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(RestTemplate.class)
    public RestTemplate notifyRestTemplate(RestTemplateBuilder builder) {
        return builder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Bean
    @ConditionalOnMissingBean
    public SmsMailService smsMailService(MailManager mailManager, SmsManager smsManager) {
        return new SmsMailService(mailManager, smsManager);
    }
}
