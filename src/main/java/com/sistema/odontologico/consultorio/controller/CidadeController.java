package com.sistema.odontologico.consultorio.controller;

import com.sistema.odontologico.consultorio.service.ConsultorioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Público (somente GET): o cadastro acontece antes do login. */
@RestController
@RequestMapping("/api/cidades")
public class CidadeController {

    private final ConsultorioService service;

    public CidadeController(ConsultorioService service) {
        this.service = service;
    }

    @GetMapping
    public List<String> listar() {
        return service.listarCidades();
    }
}
