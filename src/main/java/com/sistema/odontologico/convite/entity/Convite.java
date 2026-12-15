package com.sistema.odontologico.convite.entity;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.dentista.entity.Dentist;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Convite de uso único para um novo dentista entrar em um consultório existente. O token em si nunca é
 * guardado: só o hash SHA-256, então um vazamento do banco não revela links válidos.
 */
@Entity
@Table(name = "convite",
        indexes = @Index(name = "idx_convite_consultorio", columnList = "consultorio_id"),
        uniqueConstraints = @UniqueConstraint(name = "uk_convite_token_hash", columnNames = "token_hash"))
public class Convite {

    public enum Status { ATIVO, USADO, EXPIRADO }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consultorio_id", nullable = false)
    private Consultorio consultorio;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criado_por_id", nullable = false)
    private Dentist criadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "usado_em")
    private Instant usadoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usado_por_id")
    private Login usadoPor;

    public Convite() {
    }

    public Status status(Instant agora) {
        if (usadoEm != null) {
            return Status.USADO;
        }
        return expiraEm.isAfter(agora) ? Status.ATIVO : Status.EXPIRADO;
    }

    public Long getId() {
        return id;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public Consultorio getConsultorio() {
        return consultorio;
    }

    public void setConsultorio(Consultorio consultorio) {
        this.consultorio = consultorio;
    }

    public Dentist getCriadoPor() {
        return criadoPor;
    }

    public void setCriadoPor(Dentist criadoPor) {
        this.criadoPor = criadoPor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(Instant criadoEm) {
        this.criadoEm = criadoEm;
    }

    public Instant getExpiraEm() {
        return expiraEm;
    }

    public void setExpiraEm(Instant expiraEm) {
        this.expiraEm = expiraEm;
    }

    public Instant getUsadoEm() {
        return usadoEm;
    }

    public Login getUsadoPor() {
        return usadoPor;
    }
}
