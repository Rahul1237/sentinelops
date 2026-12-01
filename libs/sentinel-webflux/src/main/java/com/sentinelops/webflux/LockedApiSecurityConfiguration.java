package com.sentinelops.webflux;

import org.springframework.boot.actuate.autoconfigure.security.reactive.EndpointRequest;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.info.InfoEndpoint;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@Profile("!local & !test")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
public class LockedApiSecurityConfiguration {

    @Bean
    SecurityWebFilterChain lockedApiSecurity(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(exchange -> exchange
                        .matchers(EndpointRequest.to(HealthEndpoint.class, InfoEndpoint.class)).permitAll()
                        .anyExchange().authenticated())
                .exceptionHandling(handler -> handler.authenticationEntryPoint((webExchange, exception) -> {
                    webExchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                    return webExchange.getResponse().setComplete();
                }))
                .build();
    }
}
