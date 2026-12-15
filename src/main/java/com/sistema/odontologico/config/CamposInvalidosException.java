package com.sistema.odontologico.config;

import java.util.Map;

/** Validação feita nos serviços (regras que dependem de outros campos ou do banco), com erro por campo. */
public class CamposInvalidosException extends RuntimeException {

    private final transient Map<String, String> errors;

    public CamposInvalidosException(Map<String, String> errors) {
        super("Os dados informados são inválidos.");
        this.errors = Map.copyOf(errors);
    }

    public CamposInvalidosException(String campo, String mensagem) {
        this(Map.of(campo, mensagem));
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
