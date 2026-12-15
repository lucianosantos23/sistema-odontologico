package com.sistema.odontologico.autenticacao.service;

import com.sistema.odontologico.config.AttemptCounter;
import com.sistema.odontologico.config.RateLimitProperties;
import com.sistema.odontologico.config.TooManyRequestsException;
import com.sistema.odontologico.paciente.entity.EmailNormalizer;
import org.springframework.stereotype.Service;

/**
 * Bloqueia temporariamente o login após falhas repetidas, por e-mail e por IP.
 * Contar pelo e-mail digitado (exista ou não) mantém a resposta idêntica e não revela contas.
 */
@Service
public class LoginAttemptService {

    private final RateLimitProperties properties;
    private final AttemptCounter porEmail;
    private final AttemptCounter porIp;

    public LoginAttemptService(RateLimitProperties properties) {
        this.properties = properties;
        this.porEmail = new AttemptCounter(properties.loginWindow());
        this.porIp = new AttemptCounter(properties.loginWindow());
    }

    /** Deve ser chamado antes de validar a senha. */
    public void verificarBloqueio(String email, String ip) {
        String chaveEmail = EmailNormalizer.normalizar(email);
        if (porEmail.count(chaveEmail) >= properties.loginMaxFailuresPerEmail()) {
            throw new TooManyRequestsException(porEmail.secondsUntilReset(chaveEmail));
        }
        if (porIp.count(ip) >= properties.loginMaxFailuresPerIp()) {
            throw new TooManyRequestsException(porIp.secondsUntilReset(ip));
        }
    }

    public void registrarFalha(String email, String ip) {
        porEmail.increment(EmailNormalizer.normalizar(email));
        porIp.increment(ip);
    }

    public void registrarSucesso(String email) {
        porEmail.reset(EmailNormalizer.normalizar(email));
    }
}
