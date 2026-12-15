package com.sistema.odontologico.autenticacao.service;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.exception.InvalidCredentialsException;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.Patient;
import com.sistema.odontologico.paciente.repository.PatientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Único ponto que traduz o id do login (claim sub do token) no perfil do usuário. */
@Service
public class PerfilService {

    private final AuthenticationRepository logins;
    private final PatientRepository pacientes;
    private final DentistRepository dentistas;

    public PerfilService(AuthenticationRepository logins, PatientRepository pacientes, DentistRepository dentistas) {
        this.logins = logins;
        this.pacientes = pacientes;
        this.dentistas = dentistas;
    }

    /** Falha com 401 se o login não existe mais ou foi desativado. */
    @Transactional(readOnly = true)
    public Perfil buscar(Long loginId) {
        Login login = logins.findById(loginId)
                .filter(Login::isAtivo)
                .orElseThrow(InvalidCredentialsException::new);

        Patient paciente = pacientes.findByLoginId(loginId).orElse(null);
        Dentist dentista = dentistas.findByLoginId(loginId).orElse(null);

        List<Dentist> doConsultorio = List.of();
        if (paciente != null && paciente.getConsultorio() != null) {
            doConsultorio = dentistas.findByConsultorioIdOrderByNomeAscIdAsc(paciente.getConsultorio().getId());
        }
        return new Perfil(login, paciente, dentista, doConsultorio);
    }
}
