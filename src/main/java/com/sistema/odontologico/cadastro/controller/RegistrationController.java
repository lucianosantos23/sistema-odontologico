package com.sistema.odontologico.cadastro.controller;

import com.sistema.odontologico.cadastro.dtos.RegistrationRequest;
import com.sistema.odontologico.cadastro.dtos.RegistrationResponse;
import com.sistema.odontologico.cadastro.service.RegistrationService;
import com.sistema.odontologico.cadastro.service.RegistrationRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cadastro")
public class RegistrationController {

    private final RegistrationService registrationService;
    private final RegistrationRateLimiter rateLimiter;

    public RegistrationController(
            RegistrationService registrationService,
            RegistrationRateLimiter rateLimiter) {
        this.registrationService = registrationService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    public ResponseEntity<RegistrationResponse> cadastrar(
            @RequestBody @Valid RegistrationRequest dados,
            HttpServletRequest request) {

        rateLimiter.registrarTentativa(request.getRemoteAddr());
        RegistrationResponse cadastrado = registrationService.cadastrar(dados);

        return ResponseEntity.status(HttpStatus.CREATED).body(cadastrado);
    }
}
