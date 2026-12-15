package com.sistema.odontologico.consulta.repository;

import java.time.LocalDateTime;

/** Intervalo ocupado por uma consulta: começa em {@code dataHora} e dura {@code duracaoMinutos}. */
public record Ocupacao(LocalDateTime dataHora, int duracaoMinutos) {

    public LocalDateTime fim() {
        return dataHora.plusMinutes(duracaoMinutos);
    }

    /** Os intervalos [início, fim) se sobrepõem? Encostar fim com início não conta. */
    public boolean sobrepoe(LocalDateTime inicio, LocalDateTime fim) {
        return dataHora.isBefore(fim) && fim().isAfter(inicio);
    }
}
