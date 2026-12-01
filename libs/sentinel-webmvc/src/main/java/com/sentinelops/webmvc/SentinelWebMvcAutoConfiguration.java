package com.sentinelops.webmvc;

import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@AutoConfiguration(before = UserDetailsServiceAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SentinelWebMvcAutoConfiguration {

    @Bean
    FilterRegistrationBean<CorrelationFilter> correlationFilter() {
        FilterRegistrationBean<CorrelationFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new CorrelationFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        return registration;
    }

    @Bean
    InfoContributor sentinelServiceInfo(Environment environment) {
        return builder -> builder
                .withDetail("service", environment.getProperty("spring.application.name", "unknown"))
                .withDetail("boundedContext", environment.getProperty("sentinelops.bounded-context", "unspecified"))
                .withDetail("environment", environment.getProperty("sentinelops.environment", "unset"));
    }

    @Bean
    ValidationErrorsAdvice validationErrorsAdvice() {
        return new ValidationErrorsAdvice();
    }

    @Bean
    UserDetailsService noLocalUsers() {
        return username -> {
            throw new UsernameNotFoundException("No local users are configured");
        };
    }
}
