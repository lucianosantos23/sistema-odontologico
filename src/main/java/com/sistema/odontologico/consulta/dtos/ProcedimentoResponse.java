package com.sistema.odontologico.consulta.dtos;

/** Um procedimento do catálogo: código gravado nas consultas, nome exibido e duração. */
public record ProcedimentoResponse(String codigo, String nome, int minutos) {}
