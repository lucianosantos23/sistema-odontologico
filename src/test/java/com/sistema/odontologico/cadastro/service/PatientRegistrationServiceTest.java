package com.sistema.odontologico.cadastro.service;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.cadastro.dtos.RegistrationRequest;
import com.sistema.odontologico.cadastro.dtos.RegistrationResponse;
import com.sistema.odontologico.cadastro.dtos.TipoUsuario;
import com.sistema.odontologico.cadastro.exception.ConsultorioAlreadyExistsException;
import com.sistema.odontologico.cadastro.exception.EmailAlreadyRegisteredException;
import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consultorio.config.CidadesProperties;
import com.sistema.odontologico.convite.entity.Convite;
import com.sistema.odontologico.convite.exception.ConviteInvalidoException;
import com.sistema.odontologico.convite.service.ConviteService;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.consultorio.repository.ConsultorioRepository;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.Patient;
import com.sistema.odontologico.paciente.entity.Role;
import com.sistema.odontologico.paciente.repository.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PatientRegistrationServiceTest {

    private static final String SENHA = "senhaSegura123";

    private AuthenticationRepository logins;
    private PatientRepository pacientes;
    private DentistRepository dentistas;
    private ConsultorioRepository consultorios;
    private ConviteService convites;
    private PasswordEncoder passwordEncoder;
    private PatientRegistrationService service;

    @BeforeEach
    void setUp() {
        logins = mock(AuthenticationRepository.class);
        pacientes = mock(PatientRepository.class);
        dentistas = mock(DentistRepository.class);
        consultorios = mock(ConsultorioRepository.class);
        convites = mock(ConviteService.class);
        passwordEncoder = new BCryptPasswordEncoder();

        CidadesProperties cidades = new CidadesProperties();
        cidades.setCidades(List.of("Pouso Alegre"));
        service = new PatientRegistrationService(logins, pacientes, dentistas, consultorios, cidades, convites, passwordEncoder);

        when(logins.saveAndFlush(any(Login.class))).thenAnswer(inv -> {
            Login login = inv.getArgument(0);
            login.setId(1L);
            return login;
        });
    }

    private static RegistrationRequest dentista(String cidade, String consultorio) {
        return new RegistrationRequest("Dra. Ana", "Ana@Email.com ", SENHA, TipoUsuario.DENTISTA, cidade, consultorio, null, null);
    }

    private static RegistrationRequest paciente(Long consultorioId) {
        return new RegistrationRequest("Maria Silva", "maria@email.com", SENHA, TipoUsuario.PACIENTE, null, null, consultorioId, null);
    }

    private Login loginSalvo() {
        ArgumentCaptor<Login> captor = ArgumentCaptor.forClass(Login.class);
        verify(logins).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void cadastroDePacienteCriaLoginComSenhaCriptografadaEPerfilVinculadoAoConsultorio() {
        Consultorio consultorio = new Consultorio();
        consultorio.setId(8L);
        when(consultorios.findById(8L)).thenReturn(Optional.of(consultorio));

        RegistrationResponse resposta = service.cadastrar(paciente(8L));

        Login login = loginSalvo();
        assertThat(login.getRole()).isEqualTo(Role.PACIENTE);
        assertThat(login.getPassword()).isNotEqualTo(SENHA);
        assertThat(passwordEncoder.matches(SENHA, login.getPassword())).isTrue();
        ArgumentCaptor<Patient> perfil = ArgumentCaptor.forClass(Patient.class);
        verify(pacientes).save(perfil.capture());
        assertThat(perfil.getValue().getNome()).isEqualTo("Maria Silva");
        assertThat(perfil.getValue().getLogin()).isSameAs(login);
        assertThat(perfil.getValue().getConsultorio()).isSameAs(consultorio);
        verifyNoInteractions(dentistas);
        assertThat(resposta).isEqualTo(new RegistrationResponse(1L, "Maria Silva", "maria@email.com"));
    }

    @Test
    void cadastroDeDentistaCriaLoginConsultorioEDentistNaMesmaOperacao() {
        RegistrationResponse resposta = service.cadastrar(dentista("pouso alegre", "  Sorriso   Bonito "));

        Login login = loginSalvo();
        assertThat(login.getRole()).isEqualTo(Role.DENTISTA);
        assertThat(login.getEmail()).isEqualTo("ana@email.com");

        ArgumentCaptor<Consultorio> consultorio = ArgumentCaptor.forClass(Consultorio.class);
        verify(consultorios).saveAndFlush(consultorio.capture());
        assertThat(consultorio.getValue().getNome()).isEqualTo("Sorriso Bonito");
        assertThat(consultorio.getValue().getCidade()).isEqualTo("Pouso Alegre"); // nome oficial da lista
        assertThat(consultorio.getValue().getChaveNome()).isEqualTo("sorriso bonito");

        ArgumentCaptor<Dentist> dentist = ArgumentCaptor.forClass(Dentist.class);
        verify(dentistas).save(dentist.capture());
        assertThat(dentist.getValue().getLogin()).isSameAs(login);
        assertThat(dentist.getValue().getConsultorio()).isSameAs(consultorio.getValue());
        verifyNoInteractions(pacientes);
        assertThat(resposta.name()).isEqualTo("Dra. Ana");
    }

    private static RegistrationRequest dentistaComConvite(String token) {
        // cidade e nome do consultório enviados junto devem ser ignorados
        return new RegistrationRequest("Dr. Bruno", "bruno@email.com", SENHA, TipoUsuario.DENTISTA,
                "Cidade Inexistente", "Outro Nome", null, token);
    }

    @Test
    void dentistaComConviteEntraNoConsultorioDoConviteSemCriarOutro() {
        Consultorio doConvite = new Consultorio();
        doConvite.setId(8L);
        Convite convite = new Convite();
        convite.setConsultorio(doConvite);
        when(convites.buscarValido("tok")).thenReturn(convite);

        service.cadastrar(dentistaComConvite("tok"));

        Login login = loginSalvo();
        assertThat(login.getRole()).isEqualTo(Role.DENTISTA);
        verify(convites).consumir(convite, login);
        verify(consultorios, never()).saveAndFlush(any());
        verify(consultorios, never()).existsByCidadeAndChaveNome(any(), any());
        ArgumentCaptor<Dentist> dentist = ArgumentCaptor.forClass(Dentist.class);
        verify(dentistas).save(dentist.capture());
        assertThat(dentist.getValue().getConsultorio()).isSameAs(doConvite);
        assertThat(dentist.getValue().getLogin()).isSameAs(login);
    }

    @Test
    void conviteInvalidoRecebeErroNoCampoSemCriarLogin() {
        when(convites.buscarValido("ruim")).thenThrow(new ConviteInvalidoException());

        assertThatThrownBy(() -> service.cadastrar(dentistaComConvite("ruim")))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("conviteToken"));
        verify(logins, never()).saveAndFlush(any());
    }

    @Test
    void conviteUsadoPorOutraRequisicaoNoMeioDoCaminhoDesfazOCadastro() {
        Convite convite = new Convite();
        convite.setConsultorio(new Consultorio());
        when(convites.buscarValido("tok")).thenReturn(convite);
        doThrow(new ConviteInvalidoException()).when(convites).consumir(any(), any());

        assertThatThrownBy(() -> service.cadastrar(dentistaComConvite("tok")))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("conviteToken"));
        verify(dentistas, never()).save(any());
    }

    @Test
    void pacienteIgnoraOConviteToken() {
        Consultorio consultorio = new Consultorio();
        when(consultorios.findById(8L)).thenReturn(Optional.of(consultorio));

        service.cadastrar(new RegistrationRequest("Maria", "m@email.com", SENHA, TipoUsuario.PACIENTE,
                null, null, 8L, "tok"));

        verifyNoInteractions(convites);
        assertThat(loginSalvo().getRole()).isEqualTo(Role.PACIENTE);
    }

    @Test
    void consultorioComMesmoNomeNormalizadoNaMesmaCidadeEhRejeitadoSemCriarLogin() {
        when(consultorios.existsByCidadeAndChaveNome("Pouso Alegre", "sorriso bonito")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(dentista("Pouso Alegre", "SORRISO  bonito")))
                .isInstanceOf(ConsultorioAlreadyExistsException.class);
        verify(logins, never()).saveAndFlush(any());
        verify(dentistas, never()).save(any());
    }

    @Test
    void corridaNaUnicidadeDoConsultorioViraConflito() {
        when(consultorios.saveAndFlush(any(Consultorio.class))).thenThrow(new DataIntegrityViolationException("uk_consultorio_cidade_chave"));

        assertThatThrownBy(() -> service.cadastrar(dentista("Pouso Alegre", "Clínica X")))
                .isInstanceOf(ConsultorioAlreadyExistsException.class);
        verify(dentistas, never()).save(any());
    }

    @Test
    void dentistaComCidadeForaDaListaOuSemNomeDoConsultorioRecebeErroPorCampo() {
        assertThatThrownBy(() -> service.cadastrar(dentista("Cidade Inexistente", "  ")))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsKeys("cidade", "nomeConsultorio"));
        verifyNoInteractions(consultorios);
        verify(logins, never()).saveAndFlush(any());
    }

    @Test
    void pacienteSemConsultorioOuComConsultorioInexistenteRecebeErroPorCampo() {
        assertThatThrownBy(() -> service.cadastrar(paciente(null)))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("consultorioId"));

        when(consultorios.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.cadastrar(paciente(99L)))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("consultorioId"));
        verify(logins, never()).saveAndFlush(any());
    }

    @Test
    void camposDeOutroTipoSaoIgnorados() {
        Consultorio consultorio = new Consultorio();
        consultorio.setId(8L);
        when(consultorios.findById(8L)).thenReturn(Optional.of(consultorio));

        service.cadastrar(new RegistrationRequest("Maria", "m@email.com", SENHA, TipoUsuario.PACIENTE,
                "Cidade Inexistente", "Consultório Fantasma", 8L, null));

        verify(consultorios, never()).saveAndFlush(any());
        verifyNoInteractions(dentistas);
        assertThat(loginSalvo().getRole()).isEqualTo(Role.PACIENTE);
    }

    @Test
    void deveRejeitarEmailJaCadastrado() {
        when(logins.existsByEmail("maria@email.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(paciente(8L)))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(logins, never()).saveAndFlush(any());
    }

    @Test
    void deveTratarViolacaoDeUnicidadeEmCadastroConcorrente() {
        Consultorio consultorio = new Consultorio();
        when(consultorios.findById(8L)).thenReturn(Optional.of(consultorio));
        when(logins.saveAndFlush(any(Login.class))).thenThrow(new DataIntegrityViolationException("uk_login_email"));

        assertThatThrownBy(() -> service.cadastrar(paciente(8L)))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(pacientes, never()).save(any());
    }
}
