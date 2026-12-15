package com.sistema.odontologico.cadastro.service;

import com.sistema.odontologico.config.RateLimitProperties;
import com.sistema.odontologico.config.TooManyRequestsException;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegistrationRateLimiterTest {

    private final RegistrationRateLimiter limiter = new RegistrationRateLimiter(
            new RateLimitProperties(5, 30, Duration.ofMinutes(15), 2, Duration.ofHours(1)));

    @Test
    void devePermitirAteOLimiteEBloquearDepoisPorIp() {
        limiter.registrarTentativa("1.1.1.1");
        limiter.registrarTentativa("1.1.1.1");

        assertThatThrownBy(() -> limiter.registrarTentativa("1.1.1.1"))
                .isInstanceOfSatisfying(TooManyRequestsException.class,
                        ex -> assertThat(ex.getRetryAfterSeconds()).isBetween(1L, 3600L));
        assertThatCode(() -> limiter.registrarTentativa("2.2.2.2")).doesNotThrowAnyException();
    }
}
