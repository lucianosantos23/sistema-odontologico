package com.sistema.odontologico.autenticacao.service;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.paciente.entity.Patient;
import com.sistema.odontologico.paciente.entity.Role;

import java.util.List;

/**
 * Quem é o usuário do token. {@code dentistasDoConsultorio} são os dentistas do consultório do paciente
 * (os que ele pode escolher); fica vazia para dentista, ADMIN e paciente sem consultório.
 */
public record Perfil(Login login, Patient paciente, Dentist dentista, List<Dentist> dentistasDoConsultorio) {

    public Role role() {
        return login.getRole();
    }

    /** Nome do perfil; ADMIN não tem perfil e é identificado pelo e-mail. */
    public String nome() {
        if (paciente != null) {
            return paciente.getNome();
        }
        return dentista != null ? dentista.getNome() : login.getEmail();
    }
}
