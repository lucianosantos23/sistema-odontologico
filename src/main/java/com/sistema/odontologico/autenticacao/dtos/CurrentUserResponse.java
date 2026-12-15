package com.sistema.odontologico.autenticacao.dtos;

import com.sistema.odontologico.autenticacao.service.Perfil;

public record CurrentUserResponse(
        Long id,
        String name,
        String email,
        String role
) {

    public static CurrentUserResponse from(Perfil perfil) {
        return new CurrentUserResponse(
                perfil.login().getId(),
                perfil.nome(),
                perfil.login().getEmail(),
                perfil.role().name()
        );
    }
}
