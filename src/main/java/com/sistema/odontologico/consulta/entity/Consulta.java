package com.sistema.odontologico.consulta.entity;

import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.paciente.entity.Patient;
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

import java.time.LocalDateTime;

@Entity
@Table(
        name = "consulta",
        indexes = {
                @Index(name = "idx_consulta_paciente", columnList = "paciente_id"),
                @Index(name = "idx_consulta_dentista_data_hora", columnList = "dentista_id, data_hora")
        },
        // Impede duas consultas no mesmo horário da mesma agenda, mesmo em requisições simultâneas
        uniqueConstraints = @UniqueConstraint(name = "uk_consulta_dentista_data_hora", columnNames = {"dentista_id", "data_hora"}))
public class Consulta {

    public static final int OBSERVACOES_MAX = 500;
    public static final int NOME_PACIENTE_MAX = 150;
    public static final int TIPO_MAX = 20;
    public static final int DURACAO_PADRAO_MINUTOS = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dono da agenda. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dentista_id", nullable = false)
    private Dentist dentista;

    /** Só preenchido quando o próprio paciente (com conta) agendou. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paciente_id")
    private Patient paciente;

    @Column(name = "nome_paciente", nullable = false, length = NOME_PACIENTE_MAX)
    private String nomePaciente;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    /** Código do procedimento no catálogo (procedimentos.yml). */
    @Column(nullable = false, length = TIPO_MAX)
    private String tipo;

    /** Duração gravada na criação (a partir do catálogo); consultas antigas valem 30 min, o slot que tinham. */
    @Column(name = "duracao_minutos", nullable = false, columnDefinition = "integer not null default 30")
    private int duracaoMinutos = DURACAO_PADRAO_MINUTOS;

    @Column(length = OBSERVACOES_MAX)
    private String observacoes;

    public Consulta() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Dentist getDentista() {
        return dentista;
    }

    public void setDentista(Dentist dentista) {
        this.dentista = dentista;
    }

    public String getNomePaciente() {
        return nomePaciente;
    }

    public void setNomePaciente(String nomePaciente) {
        this.nomePaciente = nomePaciente;
    }

    public Patient getPaciente() {
        return paciente;
    }

    public void setPaciente(Patient paciente) {
        this.paciente = paciente;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public int getDuracaoMinutos() {
        return duracaoMinutos;
    }

    public void setDuracaoMinutos(int duracaoMinutos) {
        this.duracaoMinutos = duracaoMinutos;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public void setObservacoes(String observacoes) {
        this.observacoes = observacoes;
    }
}
