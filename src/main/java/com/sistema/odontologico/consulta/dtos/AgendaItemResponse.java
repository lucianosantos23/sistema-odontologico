package com.sistema.odontologico.consulta.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.sistema.odontologico.consulta.entity.Consulta;

import java.time.LocalTime;

/**
 * Um início da agenda. Ocupado: os campos da consulta e {@code duracaoMinutos}. Livre: {@code minutosLivres}
 * (contíguos a partir dali) e {@code agendavel} (respeita a antecedência mínima e cabe o menor procedimento).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AgendaItemResponse(
        String hora,
        Long consultaId,
        String nomePaciente,
        String tipo,
        String observacoes,
        Integer duracaoMinutos,
        Integer minutosLivres,
        Boolean agendavel
) {

    public static AgendaItemResponse livre(LocalTime hora, int minutosLivres, boolean agendavel) {
        return new AgendaItemResponse(hora.toString(), null, null, null, null, null, minutosLivres, agendavel);
    }

    public static AgendaItemResponse ocupado(Consulta consulta) {
        return new AgendaItemResponse(
                consulta.getDataHora().toLocalTime().toString(),
                consulta.getId(),
                consulta.getNomePaciente(),
                consulta.getTipo(),
                consulta.getObservacoes(),
                consulta.getDuracaoMinutos(),
                null,
                null);
    }
}
