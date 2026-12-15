package com.sistema.odontologico.convite.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** app.convite.validade: por quanto tempo um link de convite continua valendo (padrão 7 dias). */
@ConfigurationProperties("app.convite")
public class ConviteProperties {

    private Duration validade = Duration.ofDays(7);

    public Duration getValidade() {
        return validade;
    }

    public void setValidade(Duration validade) {
        this.validade = validade;
    }
}
