package com.sistema.odontologico.consulta.service;

import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consulta.config.AgendaProperties;
import com.sistema.odontologico.consulta.config.ProcedimentosProperties;
import com.sistema.odontologico.consulta.dtos.ProcedimentoResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Procedimentos e durações definidos em procedimentos.yml, validados na inicialização. */
@Service
public class CatalogoProcedimentos {

    /** Único procedimento que o paciente pode agendar. */
    public static final String AVALIACAO = "AVALIACAO";

    private static final Pattern CODIGO = Pattern.compile("[A-Z0-9_]{1,20}");
    private static final String ARQUIVO = "procedimentos.yml";

    private final Map<String, ProcedimentoResponse> porCodigo = new LinkedHashMap<>();

    public CatalogoProcedimentos(ProcedimentosProperties properties, AgendaProperties agenda) {
        Map<String, ProcedimentosProperties.Item> itens = properties.getProcedimentos();
        if (itens == null || itens.isEmpty()) {
            throw erro("nenhum procedimento definido em app.procedimentos.");
        }
        int passo = agenda.getPassoMinutos();
        itens.forEach((codigo, item) -> {
            if (!CODIGO.matcher(codigo).matches()) {
                throw erro("código \"" + codigo + "\" inválido (use de 1 a 20 caracteres entre A-Z, 0-9 e _).");
            }
            if (item == null || item.getNome() == null || item.getNome().isBlank()) {
                throw erro("o procedimento " + codigo + " precisa de um nome.");
            }
            if (item.getMinutos() <= 0) {
                throw erro("os minutos de " + codigo + " devem ser maiores que zero.");
            }
            if (passo > 0 && item.getMinutos() % passo != 0) {
                throw erro("os minutos de " + codigo + " (" + item.getMinutos()
                        + ") devem ser múltiplos de app.agenda.passo-minutos (" + passo + ").");
            }
            porCodigo.put(codigo, new ProcedimentoResponse(codigo, item.getNome().trim(), item.getMinutos()));
        });
        if (!porCodigo.containsKey(AVALIACAO)) {
            throw erro("o procedimento " + AVALIACAO + " é obrigatório (é o único que o paciente pode agendar).");
        }
    }

    public List<ProcedimentoResponse> todos() {
        return List.copyOf(porCodigo.values());
    }

    public Optional<ProcedimentoResponse> buscar(String codigo) {
        return Optional.ofNullable(codigo).map(porCodigo::get);
    }

    /** Duração (minutos) do procedimento; código fora do catálogo vira erro 400 no campo {@code tipo}. */
    public int duracaoDe(String codigo) {
        return buscar(codigo)
                .orElseThrow(() -> new CamposInvalidosException("tipo", "Procedimento inválido."))
                .minutos();
    }

    /** Menor duração do catálogo: abaixo disso nenhum procedimento cabe. */
    public int menorDuracao() {
        return porCodigo.values().stream().mapToInt(ProcedimentoResponse::minutos).min().orElseThrow();
    }

    public int maiorDuracao() {
        return porCodigo.values().stream().mapToInt(ProcedimentoResponse::minutos).max().orElseThrow();
    }

    private static IllegalStateException erro(String detalhe) {
        return new IllegalStateException("Catálogo de procedimentos inválido (" + ARQUIVO + "): " + detalhe);
    }
}
