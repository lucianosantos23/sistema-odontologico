package com.sistema.odontologico.consulta.dtos;

import com.sistema.odontologico.dentista.entity.Dentist;

/** Dentista que o paciente pode escolher: só id e nome. */
public record DentistaResponse(Long id, String nome) {

    public static DentistaResponse from(Dentist dentista) {
        return new DentistaResponse(dentista.getId(), dentista.getNome());
    }
}
