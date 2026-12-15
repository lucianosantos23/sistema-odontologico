package com.sistema.odontologico.consulta.exception;

public class ConsultaAccessDeniedException extends RuntimeException {

    public ConsultaAccessDeniedException() {
        super("Você não tem permissão para alterar esta consulta.");
    }
}
