package com.sistema.odontologico.consulta.exception;

public class ConsultaNotFoundException extends RuntimeException {

    public ConsultaNotFoundException(Long id) {
        super("Consulta " + id + " não encontrada.");
    }
}
