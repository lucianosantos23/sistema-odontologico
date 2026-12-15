package com.sistema.odontologico.consultorio.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Cidades atendidas: app.cidades=Pouso Alegre,Outra Cidade (lista fixa, sem cadastro em banco). */
@ConfigurationProperties("app")
public class CidadesProperties {

    private List<String> cidades = new ArrayList<>();

    public List<String> getCidades() {
        return cidades;
    }

    public void setCidades(List<String> cidades) {
        this.cidades = cidades.stream().map(String::trim).filter(c -> !c.isEmpty()).toList();
    }

    /** Nome oficial da cidade (como está na lista) para o texto informado, sem diferenciar caixa. */
    public Optional<String> canonica(String cidade) {
        if (cidade == null) {
            return Optional.empty();
        }
        String procurada = cidade.trim();
        return cidades.stream().filter(c -> c.equalsIgnoreCase(procurada)).findFirst();
    }
}
