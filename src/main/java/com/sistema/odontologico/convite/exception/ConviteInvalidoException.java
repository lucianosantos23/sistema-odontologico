package com.sistema.odontologico.convite.exception;

/** Mensagem única de propósito: não revela se o convite não existe, venceu ou foi usado. */
public class ConviteInvalidoException extends RuntimeException {

    public ConviteInvalidoException() {
        super("Convite inválido ou expirado.");
    }
}
