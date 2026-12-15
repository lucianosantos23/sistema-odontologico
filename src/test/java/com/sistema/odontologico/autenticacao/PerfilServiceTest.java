package com.sistema.odontologico.autenticacao;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.exception.InvalidCredentialsException;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.autenticacao.service.Perfil;
import com.sistema.odontologico.autenticacao.service.PerfilService;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.Patient;
import com.sistema.odontologico.paciente.entity.Role;
import com.sistema.odontologico.paciente.repository.PatientRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PerfilServiceTest {

    private static Login login(Long id, Role role, String email) {
        Login login = new Login();
        login.setId(id);
        login.setRole(role);
        login.setEmail(email);
        return login;
    }


    private final AuthenticationRepository logins = mock(AuthenticationRepository.class);
    private final PatientRepository pacientes = mock(PatientRepository.class);
    private final DentistRepository dentistas = mock(DentistRepository.class);
    private final PerfilService service = new PerfilService(logins, pacientes, dentistas);

    private final Consultorio consultorio = consultorio();

    private Consultorio consultorio() {
        Consultorio c = new Consultorio();
        c.setId(5L);
        return c;
    }

    @Test
    void dentistaEhDonoDaPropriaAgenda() {
        Login login = login(9L, Role.DENTISTA, "ana@email.com");
        Dentist dentista = new Dentist();
        dentista.setId(90L);
        dentista.setNome("Dra. Ana");
        when(logins.findById(9L)).thenReturn(Optional.of(login));
        when(pacientes.findByLoginId(9L)).thenReturn(Optional.empty());
        when(dentistas.findByLoginId(9L)).thenReturn(Optional.of(dentista));

        Perfil perfil = service.buscar(9L);

        assertThat(perfil.nome()).isEqualTo("Dra. Ana");
        assertThat(perfil.dentista()).isSameAs(dentista);
        assertThat(perfil.dentistasDoConsultorio()).isEmpty();
    }

    @Test
    void pacienteVeOsDentistasDoSeuConsultorio() {
        Login login = login(7L, Role.PACIENTE, "maria@email.com");
        Patient paciente = new Patient();
        paciente.setNome("Maria Silva");
        paciente.setConsultorio(consultorio);
        Dentist dentista = new Dentist();
        dentista.setId(90L);
        when(logins.findById(7L)).thenReturn(Optional.of(login));
        when(pacientes.findByLoginId(7L)).thenReturn(Optional.of(paciente));
        when(dentistas.findByLoginId(7L)).thenReturn(Optional.empty());
        Dentist outro = new Dentist();
        outro.setId(91L);
        when(dentistas.findByConsultorioIdOrderByNomeAscIdAsc(5L)).thenReturn(List.of(dentista, outro));

        Perfil perfil = service.buscar(7L);

        assertThat(perfil.nome()).isEqualTo("Maria Silva");
        assertThat(perfil.dentistasDoConsultorio()).containsExactly(dentista, outro);
    }

    @Test
    void adminSemPerfilEIdentificadoPeloEmailESemAgenda() {
        when(logins.findById(1L)).thenReturn(Optional.of(login(1L, Role.ADMIN, "admin@email.com")));
        when(pacientes.findByLoginId(1L)).thenReturn(Optional.empty());
        when(dentistas.findByLoginId(1L)).thenReturn(Optional.empty());

        Perfil perfil = service.buscar(1L);

        assertThat(perfil.nome()).isEqualTo("admin@email.com");
        assertThat(perfil.dentistasDoConsultorio()).isEmpty();
    }

    @Test
    void loginInexistenteOuInativoFalhaComoNaoAutenticado() {
        Login inativo = login(2L, Role.PACIENTE, "x@email.com");
        inativo.setAtivo(false);
        when(logins.findById(2L)).thenReturn(Optional.of(inativo));
        when(logins.findById(3L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(2L)).isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> service.buscar(3L)).isInstanceOf(InvalidCredentialsException.class);
    }
}
