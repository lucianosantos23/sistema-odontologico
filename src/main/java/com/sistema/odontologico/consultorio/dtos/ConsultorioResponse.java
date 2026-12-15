package com.sistema.odontologico.consultorio.dtos;

import com.sistema.odontologico.consultorio.entity.Consultorio;

/** Só o que a busca pública pode expor: nunca dados do dentista. */
public record ConsultorioResponse(Long id, String nome, String cidade) {

    public static ConsultorioResponse from(Consultorio consultorio) {
        return new ConsultorioResponse(consultorio.getId(), consultorio.getNome(), consultorio.getCidade());
    }
}
