package com.sistema.odontologico.consulta.dtos;

import com.sistema.odontologico.consulta.entity.Consulta;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * O paciente com conta é sempre o usuário do token. O dono da agenda é o próprio dentista ou, para o paciente, o
 * dentista escolhido, que o servidor confere se pertence ao consultório do paciente.
 */
public record ConsultaRequest(
        @NotNull(message = "A data e o horário são obrigatórios.")
        @Future(message = "A data e o horário devem ser futuros.")
        LocalDateTime dataHora,

        // Código de um procedimento do catálogo; o serviço rejeita códigos desconhecidos
        @NotBlank(message = "O tipo da consulta é obrigatório.")
        @Size(max = Consulta.TIPO_MAX, message = "Procedimento inválido.")
        String tipo,

        @Size(max = Consulta.OBSERVACOES_MAX,
                message = "As observações devem ter no máximo " + Consulta.OBSERVACOES_MAX + " caracteres.")
        String observacoes,

        // Só o dentista informa (o paciente que agenda é ele mesmo); obrigatório para ele, validado no serviço
        @Size(max = Consulta.NOME_PACIENTE_MAX,
                message = "O nome do paciente deve ter no máximo " + Consulta.NOME_PACIENTE_MAX + " caracteres.")
        String nomePaciente,

        // Só o paciente escolhe (entre os dentistas do seu consultório); o dentista sempre agenda na própria agenda
        Long dentistaId
) {

    public ConsultaRequest(LocalDateTime dataHora, String tipo, String observacoes) {
        this(dataHora, tipo, observacoes, null, null);
    }

    public ConsultaRequest(LocalDateTime dataHora, String tipo, String observacoes, String nomePaciente) {
        this(dataHora, tipo, observacoes, nomePaciente, null);
    }
}
