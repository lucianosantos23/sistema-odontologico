package com.sistema.odontologico.consulta.controller;

import com.sistema.odontologico.consulta.dtos.AgendaDiaResponse;
import com.sistema.odontologico.consulta.dtos.AgendaSemanaResponse;
import com.sistema.odontologico.consulta.dtos.ConsultaRequest;
import com.sistema.odontologico.consulta.dtos.ConsultaResponse;
import com.sistema.odontologico.consulta.dtos.DentistaResponse;
import com.sistema.odontologico.consulta.dtos.DiaDisponibilidadeResponse;
import com.sistema.odontologico.consulta.service.AgendaService;
import com.sistema.odontologico.consulta.service.ConsultaService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

/**
 * Todas as rotas exigem autenticação. O usuário é sempre o dono do token (claim sub = id do login) e a agenda
 * usada é derivada dele no servidor. O paciente pode indicar o dentista (dentistaId), mas só entre os do seu
 * consultório; o dentista usa sempre a própria agenda.
 */
@RestController
@RequestMapping("/api/consultas")
public class ConsultaController {

    private final ConsultaService consultaService;
    private final AgendaService agendaService;

    public ConsultaController(ConsultaService consultaService, AgendaService agendaService) {
        this.consultaService = consultaService;
        this.agendaService = agendaService;
    }

    @PostMapping
    public ResponseEntity<ConsultaResponse> criar(
            @RequestBody @Valid ConsultaRequest dados,
            @AuthenticationPrincipal Jwt jwt) {

        ConsultaResponse criada = consultaService.criar(loginId(jwt), dados);
        return ResponseEntity.status(HttpStatus.CREATED).body(criada);
    }

    @GetMapping
    public List<ConsultaResponse> listar(@AuthenticationPrincipal Jwt jwt) {
        return consultaService.listar(loginId(jwt));
    }

    /** Dentistas do consultório do paciente (restrito a PACIENTE no SecurityConfig). */
    @GetMapping("/dentistas")
    public List<DentistaResponse> dentistas(@AuthenticationPrincipal Jwt jwt) {
        return consultaService.dentistasDoConsultorio(loginId(jwt));
    }

    /** Dias do mês com indicação de horários livres, ex.: ?mes=2026-11. */
    @GetMapping("/disponibilidade")
    public List<DiaDisponibilidadeResponse> disponibilidade(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes,
            @RequestParam(required = false) Long dentistaId,
            @RequestParam(required = false) String tipo,
            @AuthenticationPrincipal Jwt jwt) {
        return agendaService.disponibilidade(
                consultaService.dentistaDaAgenda(loginId(jwt), dentistaId), mes,
                consultaService.duracaoParaHorarios(loginId(jwt), tipo));
    }

    /** Horários livres (HH:mm) de um dia, ex.: ?data=2026-11-27. */
    @GetMapping("/horarios")
    public List<String> horarios(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) Long dentistaId,
            @RequestParam(required = false) String tipo,
            @AuthenticationPrincipal Jwt jwt) {
        return agendaService.horariosLivres(
                        consultaService.dentistaDaAgenda(loginId(jwt), dentistaId), data,
                        consultaService.duracaoParaHorarios(loginId(jwt), tipo))
                .stream().map(LocalTime::toString).toList();
    }

    /** Agenda do dentista logado em um dia (livres e ocupados), restrita a DENTISTA no SecurityConfig. */
    @GetMapping("/agenda")
    public AgendaDiaResponse agenda(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @AuthenticationPrincipal Jwt jwt) {
        return agendaService.agendaDoDia(consultaService.dentistaDaAgenda(loginId(jwt), null), data);
    }

    /** Agenda da semana (segunda a sexta) que contém a data, restrita a DENTISTA no SecurityConfig. */
    @GetMapping("/agenda/semana")
    public AgendaSemanaResponse agendaSemana(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @AuthenticationPrincipal Jwt jwt) {
        return agendaService.agendaDaSemana(consultaService.dentistaDaAgenda(loginId(jwt), null), data);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        consultaService.cancelar(loginId(jwt), id);
        return ResponseEntity.noContent().build();
    }

    private Long loginId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
