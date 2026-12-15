package com.sistema.odontologico.consulta.exception;

/** Horário fora do expediente, em dia fechado, no passado ou sem a antecedência mínima. */
public class HorarioInvalidoException extends RuntimeException {

    public HorarioInvalidoException() {
        super("Este horário não está disponível para agendamento.");
    }
}
