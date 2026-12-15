package com.sistema.odontologico.consultorio.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(CidadesProperties.class)
public class ConsultorioConfig {
}
