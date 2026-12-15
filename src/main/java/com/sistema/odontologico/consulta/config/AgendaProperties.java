package com.sistema.odontologico.consulta.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Regras da agenda. O expediente é um texto "HH:mm-HH:mm" por dia da semana;
 * dias sem entrada (ex.: domingo) ficam fechados.
 */
@ConfigurationProperties("app.agenda")
public class AgendaProperties {

    private String zona = "America/Sao_Paulo";
    /** Granularidade dos horários de início (a duração vem do procedimento). */
    private int passoMinutos = 10;
    private int antecedenciaMinutos = 60;
    private LocalTime almocoInicio = LocalTime.of(12, 0);
    private LocalTime almocoFim = LocalTime.of(13, 0);
    private Map<DayOfWeek, String> expediente = new EnumMap<>(DayOfWeek.class);
    private List<LocalDate> feriados = new ArrayList<>();

    public String getZona() {
        return zona;
    }

    public void setZona(String zona) {
        this.zona = zona;
    }

    public int getPassoMinutos() {
        return passoMinutos;
    }

    public void setPassoMinutos(int passoMinutos) {
        this.passoMinutos = passoMinutos;
    }

    public int getAntecedenciaMinutos() {
        return antecedenciaMinutos;
    }

    public void setAntecedenciaMinutos(int antecedenciaMinutos) {
        this.antecedenciaMinutos = antecedenciaMinutos;
    }

    public LocalTime getAlmocoInicio() {
        return almocoInicio;
    }

    public void setAlmocoInicio(LocalTime almocoInicio) {
        this.almocoInicio = almocoInicio;
    }

    public LocalTime getAlmocoFim() {
        return almocoFim;
    }

    public void setAlmocoFim(LocalTime almocoFim) {
        this.almocoFim = almocoFim;
    }

    public Map<DayOfWeek, String> getExpediente() {
        return expediente;
    }

    public void setExpediente(Map<DayOfWeek, String> expediente) {
        this.expediente = expediente;
    }

    public List<LocalDate> getFeriados() {
        return feriados;
    }

    public void setFeriados(List<LocalDate> feriados) {
        this.feriados = feriados;
    }
}
