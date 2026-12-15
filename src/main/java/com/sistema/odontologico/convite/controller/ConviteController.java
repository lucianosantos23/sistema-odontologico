package com.sistema.odontologico.convite.controller;

import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteCriadoResponse;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteInfoResponse;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteResumoResponse;
import com.sistema.odontologico.convite.service.ConviteService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Gerenciar convites exige DENTISTA (SecurityConfig); só a consulta do link é pública. */
@RestController
@RequestMapping("/api/convites")
public class ConviteController {

    private final ConviteService service;

    public ConviteController(ConviteService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ConviteCriadoResponse> criar(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(service.criar(loginId(jwt)));
    }

    @GetMapping
    public List<ConviteResumoResponse> listar(@AuthenticationPrincipal Jwt jwt) {
        return service.listar(loginId(jwt));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        service.excluir(loginId(jwt), id);
        return ResponseEntity.noContent().build();
    }

    /** Público: mostra para qual consultório o link convida. */
    @GetMapping("/publico/{token}")
    public ResponseEntity<ConviteInfoResponse> consultar(@PathVariable String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.consultar(token));
    }

    private Long loginId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
