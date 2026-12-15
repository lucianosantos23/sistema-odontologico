package com.sistema.odontologico.consulta.exception;

/** Quem não tem agenda (ex.: ADMIN) não agenda nem consulta horários. */
public class AgendaNaoPermitidaException extends RuntimeException {

    public AgendaNaoPermitidaException() {
        super("Este usuário não possui agenda de consultas.");
    }
}
