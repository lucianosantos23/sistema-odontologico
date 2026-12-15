package com.sistema.odontologico.convite.dtos;

import com.sistema.odontologico.convite.entity.Convite;

import java.time.Instant;

/** DTOs do convite agrupados: são pequenos e só existem juntos. */
public final class ConviteDtos {

    private ConviteDtos() {
    }

    /** O token só aparece aqui, uma única vez; depois só existe o hash no banco. */
    public record ConviteCriadoResponse(Long id, String token, Instant expiraEm) {}

    public record ConviteResumoResponse(Long id, Instant criadoEm, Instant expiraEm, Convite.Status status, String criadoPor) {}

    /** O que o convidado vê antes de se cadastrar. */
    public record ConviteInfoResponse(String nomeConsultorio, String cidade) {}
}
