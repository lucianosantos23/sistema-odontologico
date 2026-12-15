package com.sistema.odontologico.consulta.exception;

public class TipoConsultaNaoPermitidaException extends RuntimeException {

    public TipoConsultaNaoPermitidaException() {
        super("Pacientes só podem agendar avaliação.");
    }
}
