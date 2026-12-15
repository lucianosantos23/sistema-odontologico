package com.sistema.odontologico.consultorio.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.Locale;

@Entity
@Table(name = "consultorio",
        indexes = @Index(name = "idx_consultorio_cidade_nome", columnList = "cidade, nome"),
        // Mesmo nome (sem diferenciar caixa nem espaços repetidos) só uma vez por cidade
        uniqueConstraints = @UniqueConstraint(name = "uk_consultorio_cidade_chave", columnNames = {"cidade", "chave_nome"}))
public class Consultorio {

    public static final int NOME_MAX = 150;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nome", nullable = false, length = NOME_MAX)
    private String nome;

    @Column(name = "cidade", nullable = false, length = 100)
    private String cidade;

    @Column(name = "chave_nome", nullable = false, length = NOME_MAX)
    private String chaveNome;

    public Consultorio() {
    }

    /** Minúsculo, sem espaços nas pontas e com espaços repetidos reduzidos a um. */
    public static String chave(String nome) {
        return nome == null ? null : limpar(nome).toLowerCase(Locale.ROOT);
    }

    private static String limpar(String nome) {
        return nome.trim().replaceAll("\\s+", " ");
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

    /** Guarda o nome limpo e já atualiza a chave de unicidade. */
    public void setNome(String nome) {
        this.nome = nome == null ? null : limpar(nome);
        this.chaveNome = chave(nome);
    }

    public String getCidade() {
        return cidade;
    }

    public void setCidade(String cidade) {
        this.cidade = cidade;
    }

    public String getChaveNome() {
        return chaveNome;
    }
}
