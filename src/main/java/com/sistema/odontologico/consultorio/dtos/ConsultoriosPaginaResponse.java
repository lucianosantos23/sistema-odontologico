package com.sistema.odontologico.consultorio.dtos;

import java.util.List;

public record ConsultoriosPaginaResponse(List<ConsultorioResponse> itens, boolean temMais) {}
