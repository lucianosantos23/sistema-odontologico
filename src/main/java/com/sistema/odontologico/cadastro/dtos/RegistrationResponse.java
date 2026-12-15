package com.sistema.odontologico.cadastro.dtos;

import com.sistema.odontologico.autenticacao.entity.Login;

public record RegistrationResponse(
        Long id,
        String name,
        String email
) {

    public static RegistrationResponse from(Login login, String nome) {
        return new RegistrationResponse(login.getId(), nome, login.getEmail());
    }
}
