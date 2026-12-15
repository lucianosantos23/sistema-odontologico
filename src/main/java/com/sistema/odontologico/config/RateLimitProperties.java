package com.sistema.odontologico.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.security.rate-limit")
public record RateLimitProperties(
        int loginMaxFailuresPerEmail,
        int loginMaxFailuresPerIp,
        Duration loginWindow,
        int registerMaxPerIp,
        Duration registerWindow
) {
}
