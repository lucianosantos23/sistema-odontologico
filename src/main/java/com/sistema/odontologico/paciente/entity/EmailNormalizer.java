package com.sistema.odontologico.paciente.entity;

import java.util.Locale;

/** Evita contas duplicadas por diferença de caixa ou espaços no e-mail. */
public final class EmailNormalizer {

    private EmailNormalizer() {
    }

    public static String normalizar(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
