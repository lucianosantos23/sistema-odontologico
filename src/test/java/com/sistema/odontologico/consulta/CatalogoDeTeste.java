package com.sistema.odontologico.consulta;

import com.sistema.odontologico.consulta.config.AgendaProperties;
import com.sistema.odontologico.consulta.config.ProcedimentosProperties;
import com.sistema.odontologico.consulta.service.CatalogoProcedimentos;

import java.util.LinkedHashMap;
import java.util.Map;

/** Catálogo fixo para os testes unitários, independente do procedimentos.yml editável. */
public final class CatalogoDeTeste {

    private CatalogoDeTeste() {
    }

    public static ProcedimentosProperties propriedades() {
        Map<String, Integer> minutos = new LinkedHashMap<>();
        minutos.put("AVALIACAO", 20);
        minutos.put("CANAL", 40);
        minutos.put("LIMPEZA", 30);
        minutos.put("EXTRACAO", 30);
        minutos.put("OUTROS", 30);
        return propriedades(minutos);
    }

    public static ProcedimentosProperties propriedades(Map<String, Integer> minutos) {
        ProcedimentosProperties properties = new ProcedimentosProperties();
        minutos.forEach((codigo, min) -> {
            ProcedimentosProperties.Item item = new ProcedimentosProperties.Item();
            item.setNome(codigo.charAt(0) + codigo.substring(1).toLowerCase());
            item.setMinutos(min);
            properties.getProcedimentos().put(codigo, item);
        });
        return properties;
    }

    public static CatalogoProcedimentos catalogo(AgendaProperties agenda) {
        return new CatalogoProcedimentos(propriedades(), agenda);
    }

    public static CatalogoProcedimentos catalogo() {
        return catalogo(new AgendaProperties());
    }
}
