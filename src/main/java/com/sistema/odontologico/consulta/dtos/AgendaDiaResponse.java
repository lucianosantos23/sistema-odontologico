package com.sistema.odontologico.consulta.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;

/**
 * Agenda do dentista num dia: as janelas de trabalho e um item por início da grade que não esteja coberto por
 * uma consulta em andamento. {@code passoMinutos} só vem na resposta do dia (na semana fica no topo).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AgendaDiaResponse(
        LocalDate data,
        Integer passoMinutos,
        boolean fechado,
        List<PeriodoResponse> periodos,
        List<AgendaItemResponse> itens
) {}
