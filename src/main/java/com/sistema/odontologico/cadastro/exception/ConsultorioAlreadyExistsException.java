package com.sistema.odontologico.cadastro.exception;

public class ConsultorioAlreadyExistsException extends RuntimeException {

    public ConsultorioAlreadyExistsException() {
        super("Já existe um consultório com este nome nesta cidade.");
    }
}
