package com.sentinelops.webflux;

import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.security.reactive.ReactiveUserDetailsServiceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.core.userdetails.ReactiveUserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.server.WebFilter;
import reactor.core.publisher.Mono;

@AutoConfiguration(before = ReactiveUserDetailsServiceAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
public class SentinelWebFluxAutoConfiguration {

    @Bean
    WebFilter correlationWebFilter() {
        return new CorrelationWebFilter();
    }

    @Bean
    InfoContributor sentinelServiceInfo(Environment environment) {
        return builder -> builder
                .withDetail("service", environment.getProperty("spring.application.name", "unknown"))
                .withDetail("boundedContext", environment.getProperty("sentinelops.bounded-context", "unspecified"))
                .withDetail("environment", environment.getProperty("sentinelops.environment", "unset"));
    }

    @Bean
    ReactiveUserDetailsService noLocalUsers() {
        return username -> Mono.error(new UsernameNotFoundException("No local users are configured"));
    }
}
