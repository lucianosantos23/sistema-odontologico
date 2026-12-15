package com.sistema.odontologico.autenticacao.controller;

import com.sistema.odontologico.autenticacao.dtos.AuthenticationRequest;
import com.sistema.odontologico.autenticacao.dtos.AuthenticationResponse;
import com.sistema.odontologico.autenticacao.dtos.CurrentUserResponse;
import com.sistema.odontologico.autenticacao.exception.InvalidCredentialsException;
import com.sistema.odontologico.autenticacao.service.AuthenticationService;
import com.sistema.odontologico.autenticacao.service.PerfilService;
import com.sistema.odontologico.autenticacao.service.TokenService;
import com.sistema.odontologico.autenticacao.service.LoginAttemptService;
import com.sistema.odontologico.autenticacao.entity.Login;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final TokenService tokenService;
    private final LoginAttemptService loginAttemptService;
    private final PerfilService perfilService;

    public AuthenticationController(
            AuthenticationService authenticationService,
            TokenService tokenService,
            LoginAttemptService loginAttemptService,
            PerfilService perfilService) {
        this.authenticationService = authenticationService;
        this.tokenService = tokenService;
        this.loginAttemptService = loginAttemptService;
        this.perfilService = perfilService;
    }

    @PostMapping("/login")
    public AuthenticationResponse login(
            @RequestBody @Valid AuthenticationRequest dados,
            HttpServletRequest request) {

        // Atrás de proxy reverso, habilite server.forward-headers-strategy para obter o IP real
        String ip = request.getRemoteAddr();
        loginAttemptService.verificarBloqueio(dados.email(), ip);

        Login login = authenticationService.autenticar(dados).orElse(null);
        if (login == null) {
            loginAttemptService.registrarFalha(dados.email(), ip);
            throw new InvalidCredentialsException();
        }

        loginAttemptService.registrarSucesso(dados.email());
        return tokenService.gerar(login);
    }

    /** Dados do usuário do token; também serve para o frontend validar a sessão. */
    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return CurrentUserResponse.from(
                perfilService.buscar(Long.valueOf(jwt.getSubject())));
    }
}
