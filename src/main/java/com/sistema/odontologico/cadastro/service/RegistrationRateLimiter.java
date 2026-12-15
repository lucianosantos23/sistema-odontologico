package com.sistema.odontologico.cadastro.service;

import com.sistema.odontologico.config.AttemptCounter;
import com.sistema.odontologico.config.RateLimitProperties;
import com.sistema.odontologico.config.TooManyRequestsException;
import org.springframework.stereotype.Service;

/** Limita quantos cadastros um mesmo IP pode solicitar por janela (evita criação em massa). */
@Service
public class RegistrationRateLimiter {

    private final RateLimitProperties properties;
    private final AttemptCounter porIp;

    public RegistrationRateLimiter(RateLimitProperties properties) {
        this.properties = properties;
        this.porIp = new AttemptCounter(properties.registerWindow());
    }

    public void registrarTentativa(String ip) {
        if (porIp.increment(ip) > properties.registerMaxPerIp()) {
            throw new TooManyRequestsException(porIp.secondsUntilReset(ip));
        }
    }
}
