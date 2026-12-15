package com.sistema.odontologico.paciente.entity;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Perfil de paciente; e-mail, senha e role vivem apenas em {@link Login}. */
@Entity
@Table(name = "patient",
        indexes = @Index(name = "idx_patient_consultorio", columnList = "consultorio_id"),
        uniqueConstraints = @UniqueConstraint(name = "uk_patient_login", columnNames = "login_id"))
public class Patient {

    public static final int NOME_MAX = 150;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nome", nullable = false, length = NOME_MAX)
    private String nome;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "login_id", nullable = false)
    private Login login;

    // Obrigatório em novos cadastros (validado no serviço); fica nulo só para pacientes anteriores
    // ao conceito de consultório
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "consultorio_id")
    private Consultorio consultorio;

    public Patient() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public Login getLogin() {
        return login;
    }

    public void setLogin(Login login) {
        this.login = login;
    }

    public Consultorio getConsultorio() {
        return consultorio;
    }

    public void setConsultorio(Consultorio consultorio) {
        this.consultorio = consultorio;
    }
}
