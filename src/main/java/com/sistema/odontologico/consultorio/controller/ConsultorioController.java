package com.sistema.odontologico.consultorio.controller;

import com.sistema.odontologico.consultorio.dtos.ConsultoriosPaginaResponse;
import com.sistema.odontologico.consultorio.service.ConsultorioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Público (somente GET); expõe apenas id, nome e cidade do consultório. */
@RestController
@RequestMapping("/api/consultorios")
public class ConsultorioController {

    private final ConsultorioService service;

    public ConsultorioController(ConsultorioService service) {
        this.service = service;
    }

    @GetMapping
    public ConsultoriosPaginaResponse buscar(
            @RequestParam(required = false) String cidade,
            @RequestParam(required = false) String busca,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(required = false) Integer tamanho) {
        return service.buscar(cidade, busca, pagina, tamanho);
    }
}
