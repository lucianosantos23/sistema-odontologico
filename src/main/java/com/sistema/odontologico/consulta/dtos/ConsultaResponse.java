package com.sistema.odontologico.consulta.dtos;

import com.sistema.odontologico.consulta.entity.Consulta;

import java.time.LocalDateTime;

/** {@code tipo} é o código do procedimento; o nome vem do catálogo ({@code GET /api/procedimentos}). */
public record ConsultaResponse(
        Long id,
        LocalDateTime dataHora,
        String tipo,
        int duracaoMinutos,
        String observacoes,
        String dentistaNome
) {

    public static ConsultaResponse from(Consulta consulta) {
        return new ConsultaResponse(
                consulta.getId(),
                consulta.getDataHora(),
                consulta.getTipo(),
                consulta.getDuracaoMinutos(),
                consulta.getObservacoes(),
                consulta.getDentista().getNome()
        );
    }
}
