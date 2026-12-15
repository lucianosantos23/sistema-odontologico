package com.sistema.odontologico.autenticacao.service;

import com.sistema.odontologico.autenticacao.dtos.AuthenticationRequest;
import com.sistema.odontologico.autenticacao.entity.Login;

import java.util.Optional;

public interface AuthenticationService {

    /** Devolve o login quando as credenciais conferem e a conta está ativa; vazio caso contrário. */
    Optional<Login> autenticar(AuthenticationRequest dados);
}
