package com.sistema.odontologico.consulta.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
@EnableConfigurationProperties({AgendaProperties.class, ProcedimentosProperties.class})
public class AgendaConfig {

    /** Relógio no fuso da clínica; as datas sem fuso (LocalDateTime) são sempre neste fuso. */
    @Bean
    public Clock agendaClock(AgendaProperties properties) {
        return Clock.system(ZoneId.of(properties.getZona()));
    }
}
