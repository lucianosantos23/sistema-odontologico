package com.sistema.odontologico.cadastro.exception;

public class EmailAlreadyRegisteredException extends RuntimeException {

    public EmailAlreadyRegisteredException(String email) {
        super("Já existe um cadastro com o e-mail " + email + ".");
    }
}
