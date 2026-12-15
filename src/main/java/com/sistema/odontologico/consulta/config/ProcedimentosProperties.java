package com.sistema.odontologico.consulta.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Catálogo de procedimentos lido de {@code procedimentos.yml} (app.procedimentos.CÓDIGO.{nome,minutos}).
 * A ordem do arquivo é preservada. A validação fica em {@code CatalogoProcedimentos}.
 */
@ConfigurationProperties("app")
public class ProcedimentosProperties {

    public static class Item {
        private String nome;
        private int minutos;

        public String getNome() {
            return nome;
        }

        public void setNome(String nome) {
            this.nome = nome;
        }

        public int getMinutos() {
            return minutos;
        }

        public void setMinutos(int minutos) {
            this.minutos = minutos;
        }
    }

    private Map<String, Item> procedimentos = new LinkedHashMap<>();

    public Map<String, Item> getProcedimentos() {
        return procedimentos;
    }

    public void setProcedimentos(Map<String, Item> procedimentos) {
        this.procedimentos = procedimentos;
    }
}
