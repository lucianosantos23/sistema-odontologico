package com.sistema.odontologico.consulta.controller;

import com.sistema.odontologico.consulta.dtos.ProcedimentoResponse;
import com.sistema.odontologico.consulta.service.ConsultaService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Catálogo de procedimentos (procedimentos.yml); o filtro por perfil é feito no servidor. */
@RestController
@RequestMapping("/api/procedimentos")
public class ProcedimentoController {

    private final ConsultaService consultaService;

    public ProcedimentoController(ConsultaService consultaService) {
        this.consultaService = consultaService;
    }

    /** Dentista: todos os procedimentos; paciente: só a avaliação. */
    @GetMapping
    public List<ProcedimentoResponse> listar(@AuthenticationPrincipal Jwt jwt) {
        return consultaService.procedimentosDisponiveis(Long.valueOf(jwt.getSubject()));
    }
}
