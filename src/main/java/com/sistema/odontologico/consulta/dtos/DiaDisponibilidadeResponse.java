package com.sistema.odontologico.consulta.dtos;

import java.time.LocalDate;

public record DiaDisponibilidadeResponse(LocalDate data, boolean temHorarios) {}
