package com.sistema.odontologico.consulta.exception;

/** Paciente anterior ao conceito de consultório: precisa escolher um para ter agenda. */
public class ConsultorioNaoSelecionadoException extends RuntimeException {

    public ConsultorioNaoSelecionadoException() {
        super("Selecione seu consultório para agendar consultas.");
    }
}
