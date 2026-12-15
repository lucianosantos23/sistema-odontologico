package com.sistema.odontologico.consulta.service;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.service.Perfil;
import com.sistema.odontologico.autenticacao.service.PerfilService;
import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consulta.dtos.ConsultaRequest;
import com.sistema.odontologico.consulta.CatalogoDeTeste;
import com.sistema.odontologico.consulta.dtos.ConsultaResponse;
import com.sistema.odontologico.consulta.entity.Consulta;
import com.sistema.odontologico.consulta.exception.AgendaNaoPermitidaException;
import com.sistema.odontologico.consulta.exception.ConsultaAccessDeniedException;
import com.sistema.odontologico.consulta.exception.ConsultaNotFoundException;
import com.sistema.odontologico.consulta.exception.ConsultorioNaoSelecionadoException;
import com.sistema.odontologico.consulta.exception.HorarioIndisponivelException;
import com.sistema.odontologico.consulta.exception.HorarioInvalidoException;
import com.sistema.odontologico.consulta.exception.TipoConsultaNaoPermitidaException;
import com.sistema.odontologico.consulta.repository.ConsultaRepository;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.Patient;
import com.sistema.odontologico.paciente.entity.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ConsultaServiceTest {

    private static final Long LOGIN_PACIENTE = 7L;
    private static final Long LOGIN_DENTISTA = 9L;
    private static final Long ID_PACIENTE = 70L;
    private static final Long ID_DENTISTA = 90L;
    private static final LocalDateTime DATA_HORA = LocalDateTime.now().plusDays(3).withSecond(0).withNano(0);

    private ConsultaRepository consultaRepository;
    private PerfilService perfilService;
    private AgendaService agendaService;
    private DentistRepository dentistRepository;
    private ConsultaService service;

    private Dentist dentista;
    private Patient paciente;
    private Consultorio consultorio;

    @BeforeEach
    void setUp() {
        consultaRepository = mock(ConsultaRepository.class);
        perfilService = mock(PerfilService.class);
        agendaService = mock(AgendaService.class);
        dentistRepository = mock(DentistRepository.class);
        service = new ConsultaService(
                consultaRepository, perfilService, agendaService, CatalogoDeTeste.catalogo(), dentistRepository);

        consultorio = new Consultorio();
        consultorio.setId(5L);

        Login loginDentista = login(LOGIN_DENTISTA, Role.DENTISTA);
        dentista = new Dentist();
        dentista.setId(ID_DENTISTA);
        dentista.setNome("Dra. Ana");
        dentista.setLogin(loginDentista);
        dentista.setConsultorio(consultorio);

        Login loginPaciente = login(LOGIN_PACIENTE, Role.PACIENTE);
        paciente = new Patient();
        paciente.setId(ID_PACIENTE);
        paciente.setNome("Maria Silva");
        paciente.setLogin(loginPaciente);
        paciente.setConsultorio(consultorio);

        when(dentistRepository.findByIdForUpdate(any())).thenAnswer(inv -> Optional.of(dentista));
        when(perfilService.buscar(LOGIN_PACIENTE)).thenReturn(new Perfil(loginPaciente, paciente, null, List.of(dentista)));
        when(perfilService.buscar(LOGIN_DENTISTA)).thenReturn(new Perfil(loginDentista, null, dentista, List.of()));
        when(consultaRepository.saveAndFlush(any(Consulta.class))).thenAnswer(inv -> {
            Consulta c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
    }

    private static Login login(Long id, Role role) {
        Login login = new Login();
        login.setId(id);
        login.setEmail("u" + id + "@teste.com");
        login.setRole(role);
        return login;
    }

    private Consulta consulta(Long id, Dentist dono, Patient quem) {
        Consulta c = new Consulta();
        c.setId(id);
        c.setDentista(dono);
        c.setPaciente(quem);
        c.setNomePaciente("Alguém");
        c.setDataHora(DATA_HORA);
        c.setTipo("AVALIACAO");
        return c;
    }

    private Consulta salva() {
        ArgumentCaptor<Consulta> captor = ArgumentCaptor.forClass(Consulta.class);
        verify(consultaRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void pacienteAgendaNaAgendaDoDentistaDoSeuConsultorioComONomeDoPerfil() {
        ConsultaResponse resposta = service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA.plusSeconds(30), "AVALIACAO", "  dor  ", "Outro Nome"));

        Consulta salva = salva();
        assertThat(salva.getDentista()).isSameAs(dentista);
        assertThat(salva.getPaciente()).isSameAs(paciente);
        assertThat(salva.getNomePaciente()).isEqualTo("Maria Silva"); // o nome enviado é ignorado
        assertThat(salva.getDataHora()).isEqualTo(DATA_HORA);
        assertThat(salva.getObservacoes()).isEqualTo("dor");
        assertThat(resposta.id()).isEqualTo(1L);
        verify(dentistRepository).findByIdForUpdate(ID_DENTISTA);
    }

    @Test
    void dentistaAgendaNaPropriaAgendaComPacienteSoPorNome() {
        service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "CANAL", null, "  João Souza  "));

        Consulta salva = salva();
        assertThat(salva.getDentista()).isSameAs(dentista);
        assertThat(salva.getPaciente()).isNull();
        assertThat(salva.getNomePaciente()).isEqualTo("João Souza");
        assertThat(salva.getTipo()).isEqualTo("CANAL");
    }

    @Test
    void dentistaPrecisaInformarONomeDoPaciente() {
        for (String nome : new String[]{null, "", "   "}) {
            assertThatThrownBy(() -> service.criar(LOGIN_DENTISTA,
                    new ConsultaRequest(DATA_HORA, "AVALIACAO", null, nome)))
                    .isInstanceOfSatisfying(CamposInvalidosException.class,
                            ex -> assertThat(ex.getErrors()).containsKey("nomePaciente"));
        }
        verify(consultaRepository, never()).saveAndFlush(any());
    }

    @Test
    void deveRejeitarTipoDiferenteDeAvaliacaoParaPacienteSemConsultarHorarios() {
        assertThatThrownBy(() -> service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "LIMPEZA", null)))
                .isInstanceOf(TipoConsultaNaoPermitidaException.class);
        verify(agendaService, never()).validarHorario(any(), anyInt());
        verify(dentistRepository, never()).findByIdForUpdate(any());
        verify(consultaRepository, never()).saveAndFlush(any());
    }

    @Test
    void devePermitirQualquerTipoParaDentista() {
        for (String tipo : List.of("AVALIACAO", "LIMPEZA", "CANAL", "EXTRACAO", "OUTROS")) {
            assertThat(service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, tipo, null, "Paciente")).tipo())
                    .isEqualTo(tipo);
        }
    }

    @Test
    void pacienteSemConsultorioRecebeAvisoParaSelecionar() {
        paciente.setConsultorio(null);
        Login login = paciente.getLogin();
        when(perfilService.buscar(LOGIN_PACIENTE)).thenReturn(new Perfil(login, paciente, null, List.of()));

        assertThatThrownBy(() -> service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "AVALIACAO", null)))
                .isInstanceOf(ConsultorioNaoSelecionadoException.class);
        assertThatThrownBy(() -> service.dentistaDaAgenda(LOGIN_PACIENTE, null))
                .isInstanceOf(ConsultorioNaoSelecionadoException.class);
    }

    @Test
    void adminNaoTemAgenda() {
        Login admin = login(1L, Role.ADMIN);
        when(perfilService.buscar(1L)).thenReturn(new Perfil(admin, null, null, List.of()));

        assertThatThrownBy(() -> service.criar(1L, new ConsultaRequest(DATA_HORA, "AVALIACAO", null, "X")))
                .isInstanceOf(AgendaNaoPermitidaException.class);
        assertThatThrownBy(() -> service.dentistaDaAgenda(1L, null)).isInstanceOf(AgendaNaoPermitidaException.class);
    }

    @Test
    void dentistaDaAgendaDerivaDoToken() {
        assertThat(service.dentistaDaAgenda(LOGIN_DENTISTA, null)).isEqualTo(ID_DENTISTA);
        assertThat(service.dentistaDaAgenda(LOGIN_PACIENTE, null)).isEqualTo(ID_DENTISTA); // único do consultório
    }

    private Dentist outroDentistaDoConsultorio() {
        Dentist outro = new Dentist();
        outro.setId(91L);
        outro.setNome("Dr. Bruno");
        outro.setConsultorio(consultorio);
        Perfil perfil = new Perfil(paciente.getLogin(), paciente, null, List.of(dentista, outro));
        when(perfilService.buscar(LOGIN_PACIENTE)).thenReturn(perfil);
        return outro;
    }

    @Test
    void pacienteEscolheEntreOsDentistasDoSeuConsultorio() {
        Dentist outro = outroDentistaDoConsultorio();

        assertThat(service.dentistaDaAgenda(LOGIN_PACIENTE, 91L)).isEqualTo(91L);
        service.criar(LOGIN_PACIENTE, new ConsultaRequest(DATA_HORA, "AVALIACAO", null, null, 91L));

        assertThat(salva().getDentista()).isSameAs(outro);
        verify(dentistRepository).findByIdForUpdate(91L);
    }

    @Test
    void comVariosDentistasOPacienteSemEscolherRecebeErroNoCampo() {
        outroDentistaDoConsultorio();

        assertThatThrownBy(() -> service.dentistaDaAgenda(LOGIN_PACIENTE, null))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("dentistaId"));
        assertThatThrownBy(() -> service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "AVALIACAO", null)))
                .isInstanceOf(CamposInvalidosException.class);
        verify(consultaRepository, never()).saveAndFlush(any());
    }

    @Test
    void pacienteNaoUsaAAgendaDeDentistaDeOutroConsultorio() {
        assertThatThrownBy(() -> service.dentistaDaAgenda(LOGIN_PACIENTE, 555L))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("dentistaId"));
        assertThatThrownBy(() -> service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "AVALIACAO", null, null, 555L)))
                .isInstanceOf(CamposInvalidosException.class);
        verify(consultaRepository, never()).saveAndFlush(any());
    }

    @Test
    void dentistaIgnoraODentistaIdEnviadoEUsaSempreAPropriaAgenda() {
        assertThat(service.dentistaDaAgenda(LOGIN_DENTISTA, 555L)).isEqualTo(ID_DENTISTA);
        service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "CANAL", null, "X", 555L));

        assertThat(salva().getDentista()).isSameAs(dentista);
    }

    @Test
    void listaOsDentistasDoConsultorioDoPaciente() {
        outroDentistaDoConsultorio();

        assertThat(service.dentistasDoConsultorio(LOGIN_PACIENTE))
                .extracting("id", "nome").containsExactly(
                        org.assertj.core.groups.Tuple.tuple(ID_DENTISTA, "Dra. Ana"),
                        org.assertj.core.groups.Tuple.tuple(91L, "Dr. Bruno"));
        assertThatThrownBy(() -> service.dentistasDoConsultorio(LOGIN_DENTISTA))
                .isInstanceOf(AgendaNaoPermitidaException.class);
    }

    @Test
    void deveGuardarObservacoesEmBrancoComoNulo() {
        ConsultaResponse resposta = service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "AVALIACAO", "   "));

        assertThat(resposta.observacoes()).isNull();
    }

    @Test
    void deveRejeitarHorarioJaAgendadoNaMesmaAgenda() {
        existente(DATA_HORA, 20);

        assertThatThrownBy(() -> service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "AVALIACAO", null)))
                .isInstanceOf(HorarioIndisponivelException.class);
        verify(consultaRepository, never()).saveAndFlush(any());
    }

    private void existente(LocalDateTime inicio, int minutos) {
        Consulta c = consulta(50L, dentista, null);
        c.setDataHora(inicio);
        c.setDuracaoMinutos(minutos);
        when(consultaRepository.findDaAgendaBetween(any(), any(), any())).thenReturn(List.of(c));
    }

    private void assertOcupado(String tipo, LocalDateTime inicio) {
        assertThatThrownBy(() -> service.criar(LOGIN_DENTISTA, new ConsultaRequest(inicio, tipo, null, "Paciente")))
                .isInstanceOf(HorarioIndisponivelException.class)
                .hasMessageContaining("Já existe uma consulta");
    }

    @Test
    void gravaADuracaoDoCatalogoNaCriacao() {
        service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "CANAL", null, "Paciente"));
        assertThat(salva().getDuracaoMinutos()).isEqualTo(40);
    }

    @Test
    void tipoForaDoCatalogoViraErroNoCampoTipo() {
        assertThatThrownBy(() -> service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "INEXISTENTE", null, "Paciente")))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsEntry("tipo", "Procedimento inválido."));
        verify(consultaRepository, never()).saveAndFlush(any());
    }

    @Test
    void inicioDentroDeOutraConsultaEhHorarioOcupado() {
        existente(DATA_HORA.minusMinutes(10), 40); // ocupa de -10 a +30
        assertOcupado("AVALIACAO", DATA_HORA);
    }

    @Test
    void terminoInvadindoAConsultaSeguinteNaoCabe() {
        existente(DATA_HORA.plusMinutes(30), 20); // a avaliação de 20 min cabe, o canal de 40 não
        service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "AVALIACAO", null, "Paciente"));

        assertThatThrownBy(() -> service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "CANAL", null, "Paciente")))
                .isInstanceOf(HorarioIndisponivelException.class)
                .hasMessageContaining("não cabe");
    }

    @Test
    void encostarFimComInicioNaoConflita() {
        existente(DATA_HORA.plusMinutes(40), 30); // o canal termina exatamente quando a seguinte começa
        existente2(DATA_HORA.minusMinutes(30), 30);
        service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "CANAL", null, "Paciente"));
        verify(consultaRepository).saveAndFlush(any(Consulta.class));
    }

    private void existente2(LocalDateTime inicio, int minutos) {
        Consulta antes = consulta(51L, dentista, null);
        antes.setDataHora(inicio);
        antes.setDuracaoMinutos(minutos);
        Consulta depois = consulta(50L, dentista, null);
        depois.setDataHora(DATA_HORA.plusMinutes(40));
        depois.setDuracaoMinutos(30);
        when(consultaRepository.findDaAgendaBetween(any(), any(), any())).thenReturn(List.of(antes, depois));
    }

    @Test
    void consultaQueCobreExatamenteOVaoCabe() {
        existente2(DATA_HORA.minusMinutes(30), 30);
        service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "CANAL", null, "Paciente"));
        verify(consultaRepository).saveAndFlush(any(Consulta.class));
    }

    @Test
    void travaALinhaDoDentistaAntesDeConferirASobreposicao() {
        service.criar(LOGIN_DENTISTA, new ConsultaRequest(DATA_HORA, "AVALIACAO", null, "Paciente"));

        var ordem = inOrder(dentistRepository, consultaRepository);
        ordem.verify(dentistRepository).findByIdForUpdate(ID_DENTISTA);
        ordem.verify(consultaRepository).findDaAgendaBetween(eq(ID_DENTISTA), any(), any());
    }

    @Test
    void procedimentosDoDentistaSaoTodosEDoPacienteSoAvaliacao() {
        assertThat(service.procedimentosDisponiveis(LOGIN_DENTISTA)).extracting("codigo")
                .containsExactly("AVALIACAO", "CANAL", "LIMPEZA", "EXTRACAO", "OUTROS");
        assertThat(service.procedimentosDisponiveis(LOGIN_PACIENTE)).extracting("codigo").containsExactly("AVALIACAO");
    }

    @Test
    void duracaoParaHorariosForcaAvaliacaoParaOPaciente() {
        assertThat(service.duracaoParaHorarios(LOGIN_PACIENTE, "CANAL")).isEqualTo(20);
        assertThat(service.duracaoParaHorarios(LOGIN_DENTISTA, "CANAL")).isEqualTo(40);
        assertThat(service.duracaoParaHorarios(LOGIN_DENTISTA, null)).isEqualTo(20);
        assertThatThrownBy(() -> service.duracaoParaHorarios(LOGIN_DENTISTA, "XYZ"))
                .isInstanceOf(CamposInvalidosException.class);
    }

    @Test
    void deveRejeitarHorarioInvalidoSemConsultarOBanco() {
        doThrow(new HorarioInvalidoException()).when(agendaService).validarHorario(DATA_HORA, 20);

        assertThatThrownBy(() -> service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "AVALIACAO", null)))
                .isInstanceOf(HorarioInvalidoException.class);
        verify(dentistRepository, never()).findByIdForUpdate(any());
        verify(consultaRepository, never()).saveAndFlush(any());
    }

    @Test
    void deveTratarConstraintUnicaComoHorarioIndisponivelEmRequisicoesSimultaneas() {
        when(consultaRepository.saveAndFlush(any(Consulta.class)))
                .thenThrow(new DataIntegrityViolationException("uk_consulta_dentista_data_hora"));

        assertThatThrownBy(() -> service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "AVALIACAO", null)))
                .isInstanceOf(HorarioIndisponivelException.class);
    }

    @Test
    void naoDeveMascararOutraViolacaoDeIntegridadeComoHorarioIndisponivel() {
        when(consultaRepository.saveAndFlush(any(Consulta.class)))
                .thenThrow(new DataIntegrityViolationException("null value in column \"status\""));

        assertThatThrownBy(() -> service.criar(LOGIN_PACIENTE,
                new ConsultaRequest(DATA_HORA, "AVALIACAO", null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deveListarApenasConsultasDoPaciente() {
        when(consultaRepository.findByPacienteIdOrderByDataHoraAsc(ID_PACIENTE))
                .thenReturn(List.of(consulta(1L, dentista, paciente)));

        assertThat(service.listar(LOGIN_PACIENTE)).extracting(ConsultaResponse::id).containsExactly(1L);
        assertThat(service.listar(LOGIN_DENTISTA)).isEmpty();
    }

    @Test
    void pacienteCancelaApenasAsProprias() {
        Consulta propria = consulta(1L, dentista, paciente);
        when(consultaRepository.findById(1L)).thenReturn(Optional.of(propria));

        service.cancelar(LOGIN_PACIENTE, 1L);

        verify(consultaRepository).delete(propria);
    }

    @Test
    void pacienteNaoCancelaConsultaDeOutroPacienteNemAMarcadaPeloDentista() {
        Patient outro = new Patient();
        outro.setId(71L);
        when(consultaRepository.findById(1L)).thenReturn(Optional.of(consulta(1L, dentista, outro)));
        when(consultaRepository.findById(2L)).thenReturn(Optional.of(consulta(2L, dentista, null)));

        assertThatThrownBy(() -> service.cancelar(LOGIN_PACIENTE, 1L)).isInstanceOf(ConsultaAccessDeniedException.class);
        assertThatThrownBy(() -> service.cancelar(LOGIN_PACIENTE, 2L)).isInstanceOf(ConsultaAccessDeniedException.class);
        verify(consultaRepository, never()).delete(any());
    }

    @Test
    void dentistaCancelaQualquerConsultaDaPropriaAgenda() {
        Consulta doPaciente = consulta(1L, dentista, paciente);
        Consulta marcadaPorEle = consulta(2L, dentista, null);
        when(consultaRepository.findById(1L)).thenReturn(Optional.of(doPaciente));
        when(consultaRepository.findById(2L)).thenReturn(Optional.of(marcadaPorEle));

        service.cancelar(LOGIN_DENTISTA, 1L);
        service.cancelar(LOGIN_DENTISTA, 2L);

        verify(consultaRepository).delete(doPaciente);
        verify(consultaRepository).delete(marcadaPorEle);
    }

    @Test
    void dentistaNaoCancelaConsultaDeOutroDentista() {
        Dentist outroDentista = new Dentist();
        outroDentista.setId(91L);
        when(consultaRepository.findById(1L)).thenReturn(Optional.of(consulta(1L, outroDentista, paciente)));

        assertThatThrownBy(() -> service.cancelar(LOGIN_DENTISTA, 1L)).isInstanceOf(ConsultaAccessDeniedException.class);
        verify(consultaRepository, never()).delete(any());
    }

    @Test
    void deveRetornarNaoEncontradoParaConsultaInexistente() {
        when(consultaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cancelar(LOGIN_PACIENTE, 99L)).isInstanceOf(ConsultaNotFoundException.class);
        verify(consultaRepository, never()).delete(any());
    }
}
