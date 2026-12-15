package com.sistema.odontologico.consulta.dtos;

import java.time.LocalDate;
import java.util.List;

/** Agenda do dentista na semana útil: de {@code inicio} (segunda) a {@code fim} (sexta), um item por dia. */
public record AgendaSemanaResponse(LocalDate inicio, LocalDate fim, int passoMinutos, List<AgendaDiaResponse> dias) {}
