package com.sistema.odontologico.consulta;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.consulta.dtos.AgendaItemResponse;
import com.sistema.odontologico.consulta.dtos.ConsultaRequest;
import com.sistema.odontologico.consulta.dtos.ConsultaResponse;
import com.sistema.odontologico.consulta.entity.Consulta;
import com.sistema.odontologico.consulta.exception.ConsultaAccessDeniedException;
import com.sistema.odontologico.consulta.exception.ConsultorioNaoSelecionadoException;
import com.sistema.odontologico.consulta.exception.HorarioIndisponivelException;
import com.sistema.odontologico.consulta.exception.TipoConsultaNaoPermitidaException;
import com.sistema.odontologico.consulta.repository.ConsultaRepository;
import com.sistema.odontologico.consulta.service.AgendaService;
import com.sistema.odontologico.consulta.service.ConsultaService;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.consultorio.repository.ConsultorioRepository;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.Patient;
import com.sistema.odontologico.paciente.entity.Role;
import com.sistema.odontologico.paciente.repository.PatientRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Consultas por dentista (agenda isolada). Usa o banco do .env; cada teste é revertido ao final. */
@SpringBootTest
@Transactional
class ConsultaIntegrationTest {

    // Segunda-feira dentro do expediente e fora da lista de feriados
    private static final LocalDateTime HORARIO = LocalDateTime.of(2030, 1, 7, 10, 0);

    @Autowired
    private ConsultaService service;

    @Autowired
    private AgendaService agendaService;

    @Autowired
    private ConsultaRepository consultaRepository;

    @Autowired
    private AuthenticationRepository logins;

    @Autowired
    private PatientRepository pacientes;

    @Autowired
    private DentistRepository dentistas;

    @Autowired
    private ConsultorioRepository consultorios;

    /** Cria login + consultório + dentista. */
    private Dentist novoDentista(String nome) {
        Consultorio c = new Consultorio();
        c.setNome("Clinica " + UUID.randomUUID());
        c.setCidade("Pouso Alegre");
        consultorios.saveAndFlush(c);

        Dentist d = new Dentist();
        d.setNome(nome);
        d.setLogin(novoLogin(Role.DENTISTA));
        d.setConsultorio(c);
        return dentistas.saveAndFlush(d);
    }

    /** Segundo dentista no mesmo consultório (permitido: o convite leva mais de um dentista a ele). */
    private Dentist novoDentistaNoConsultorio(String nome, Consultorio consultorio) {
        Dentist d = new Dentist();
        d.setNome(nome);
        d.setLogin(novoLogin(Role.DENTISTA));
        d.setConsultorio(consultorio);
        return dentistas.saveAndFlush(d);
    }

    private Patient novoPaciente(String nome, Consultorio consultorio) {
        Patient p = new Patient();
        p.setNome(nome);
        p.setLogin(novoLogin(Role.PACIENTE));
        p.setConsultorio(consultorio);
        return pacientes.saveAndFlush(p);
    }

    private Login novoLogin(Role role) {
        Login l = new Login();
        l.setEmail(UUID.randomUUID() + "@teste.com");
        l.setPassword("hash");
        l.setRole(role);
        return logins.saveAndFlush(l);
    }

    private ConsultaResponse agendarComoPaciente(Patient p, LocalDateTime horario) {
        return service.criar(p.getLogin().getId(), new ConsultaRequest(horario, "AVALIACAO", null));
    }

    private ConsultaResponse agendarComoDentista(Dentist d, LocalDateTime horario, String paciente) {
        return service.criar(d.getLogin().getId(), new ConsultaRequest(horario, "CANAL", null, paciente));
    }

    @Test
    void pacienteAgendaNaAgendaDoDentistaDoSeuConsultorioComSeuNome() {
        Dentist dentista = novoDentista("Dra. Ana");
        Patient paciente = novoPaciente("Maria Silva", dentista.getConsultorio());

        Long id = agendarComoPaciente(paciente, HORARIO).id();

        Consulta salva = consultaRepository.findById(id).orElseThrow();
        assertThat(salva.getDentista().getId()).isEqualTo(dentista.getId());
        assertThat(salva.getPaciente().getId()).isEqualTo(paciente.getId());
        assertThat(salva.getNomePaciente()).isEqualTo("Maria Silva");
    }

    @Test
    void dentistaAgendaSemPacienteComContaGravandoSoOnome() {
        Dentist dentista = novoDentista("Dra. Ana");

        Long id = agendarComoDentista(dentista, HORARIO, "João Souza").id();

        Consulta salva = consultaRepository.findById(id).orElseThrow();
        assertThat(salva.getDentista().getId()).isEqualTo(dentista.getId());
        assertThat(salva.getPaciente()).isNull();
        assertThat(salva.getNomePaciente()).isEqualTo("João Souza");
    }

    @Test
    void pacienteNaoAgendaTipoDiferenteDeAvaliacao() {
        Patient paciente = novoPaciente("Maria", novoDentista("Dra. Ana").getConsultorio());

        assertThatThrownBy(() -> service.criar(paciente.getLogin().getId(),
                new ConsultaRequest(HORARIO, "CANAL", null)))
                .isInstanceOf(TipoConsultaNaoPermitidaException.class);
    }

    @Test
    void pacienteLegadoSemConsultorioRecebeAvisoParaSelecionar() {
        Patient legado = novoPaciente("Legado", null);

        assertThatThrownBy(() -> agendarComoPaciente(legado, HORARIO))
                .isInstanceOf(ConsultorioNaoSelecionadoException.class);
    }

    @Test
    void dentistasDiferentesPodemTerConsultasNoMesmoHorarioMasNoMesmoDentistaNao() {
        Dentist a = novoDentista("Dra. Ana");
        Dentist b = novoDentista("Dr. Bruno");

        agendarComoDentista(a, HORARIO, "Paciente 1");
        agendarComoDentista(b, HORARIO, "Paciente 2");

        assertThatThrownBy(() -> agendarComoDentista(a, HORARIO, "Paciente 3"))
                .isInstanceOf(HorarioIndisponivelException.class);
    }

    @Test
    void pacienteEscolheEntreDoisDentistasDoMesmoConsultorio() {
        Dentist ana = novoDentista("Dra. Ana");
        Dentist bruno = novoDentistaNoConsultorio("Dr. Bruno", ana.getConsultorio());
        Patient paciente = novoPaciente("Maria", ana.getConsultorio());

        // Com dois dentistas é preciso escolher
        assertThatThrownBy(() -> agendarComoPaciente(paciente, HORARIO))
                .isInstanceOf(com.sistema.odontologico.config.CamposInvalidosException.class);

        Long id = service.criar(paciente.getLogin().getId(),
                new ConsultaRequest(HORARIO, "AVALIACAO", null, null, bruno.getId())).id();

        assertThat(consultaRepository.findById(id).orElseThrow().getDentista().getId()).isEqualTo(bruno.getId());
        assertThat(service.dentistasDoConsultorio(paciente.getLogin().getId()))
                .extracting("nome").containsExactly("Dr. Bruno", "Dra. Ana");
    }

    @Test
    void pacienteNaoEscolheDentistaDeOutroConsultorio() {
        Dentist doOutro = novoDentista("Dr. Outro");
        Patient paciente = novoPaciente("Maria", novoDentista("Dra. Ana").getConsultorio());

        assertThatThrownBy(() -> service.criar(paciente.getLogin().getId(),
                new ConsultaRequest(HORARIO, "AVALIACAO", null, null, doOutro.getId())))
                .isInstanceOf(com.sistema.odontologico.config.CamposInvalidosException.class);
    }

    @Test
    void bancoRecusaDuasConsultasNoMesmoHorarioDoMesmoDentista() {
        Dentist dentista = novoDentista("Dra. Ana");
        consultaRepository.saveAndFlush(consulta(dentista, "A"));

        // Grava direto no repositório, sem a checagem do service: quem barra é a constraint do banco
        assertThatThrownBy(() -> consultaRepository.saveAndFlush(consulta(dentista, "B")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void horariosEDisponibilidadeSaoIsoladosPorDentista() {
        Dentist a = novoDentista("Dra. Ana");
        Dentist b = novoDentista("Dr. Bruno");
        agendarComoDentista(a, HORARIO, "Paciente 1");

        assertThat(agendaService.horariosLivres(a.getId(), HORARIO.toLocalDate(), 20)).doesNotContain(LocalTime.of(10, 0));
        assertThat(agendaService.horariosLivres(b.getId(), HORARIO.toLocalDate(), 20)).contains(LocalTime.of(10, 0));
        assertThat(service.dentistaDaAgenda(a.getLogin().getId(), null)).isEqualTo(a.getId());
    }

    @Test
    void agendaMostraSoAsConsultasDoDentistaLogado() {
        Dentist a = novoDentista("Dra. Ana");
        Dentist b = novoDentista("Dr. Bruno");
        agendarComoDentista(a, HORARIO, "Paciente da Ana");
        agendarComoDentista(b, HORARIO.plusHours(1), "Paciente do Bruno");

        var agendaA = agendaService.agendaDoDia(a.getId(), HORARIO.toLocalDate());
        var agendaB = agendaService.agendaDoDia(b.getId(), HORARIO.toLocalDate());

        assertThat(agendaA.itens()).extracting(AgendaItemResponse::nomePaciente)
                .contains("Paciente da Ana").doesNotContain("Paciente do Bruno");
        assertThat(agendaB.itens()).extracting(AgendaItemResponse::nomePaciente)
                .contains("Paciente do Bruno").doesNotContain("Paciente da Ana");
    }

    @Test
    void agendaDaSemanaMostraSoAsConsultasDoDentistaLogado() {
        Dentist a = novoDentista("Dra. Ana");
        Dentist b = novoDentista("Dr. Bruno");
        agendarComoDentista(a, HORARIO, "Paciente da Ana");
        agendarComoDentista(b, HORARIO.plusHours(1), "Paciente do Bruno");

        var semanaA = agendaService.agendaDaSemana(a.getId(), HORARIO.toLocalDate());

        assertThat(semanaA.dias()).flatExtracting(d -> d.itens()).extracting(AgendaItemResponse::nomePaciente)
                .contains("Paciente da Ana").doesNotContain("Paciente do Bruno");
    }

    @Test
    void gravaADuracaoDoCatalogoEBloqueiaOIntervaloInteiro() {
        Dentist a = novoDentista("Dra. Ana");
        ConsultaResponse canal = agendarComoDentista(a, HORARIO, "Paciente 1"); // canal: 40 min

        assertThat(canal.duracaoMinutos()).isEqualTo(40);
        // 10:00–10:40 ocupado: 10:20 cai dentro e 10:30 também; 10:40 está livre
        assertThatThrownBy(() -> service.criar(a.getLogin().getId(),
                new ConsultaRequest(HORARIO.plusMinutes(20), "AVALIACAO", null, "Paciente 2")))
                .isInstanceOf(HorarioIndisponivelException.class);
        assertThat(service.criar(a.getLogin().getId(),
                new ConsultaRequest(HORARIO.plusMinutes(40), "AVALIACAO", null, "Paciente 3")).duracaoMinutos())
                .isEqualTo(20);
        assertThat(agendaService.horariosLivres(a.getId(), HORARIO.toLocalDate(), 20))
                .doesNotContain(LocalTime.of(10, 0), LocalTime.of(10, 30)).contains(LocalTime.of(9, 40), LocalTime.of(11, 0));
    }

    @Test
    void agendamentoNaoAtravessaOAlmoco() {
        Dentist a = novoDentista("Dra. Ana");
        assertThatThrownBy(() -> service.criar(a.getLogin().getId(),
                new ConsultaRequest(HORARIO.withHour(11).withMinute(50), "AVALIACAO", null, "Paciente")))
                .isInstanceOf(com.sistema.odontologico.consulta.exception.HorarioInvalidoException.class);
    }

    @Test
    void pacienteCancelaAsProprias() {
        Dentist dentista = novoDentista("Dra. Ana");
        Patient paciente = novoPaciente("Maria", dentista.getConsultorio());
        Long id = agendarComoPaciente(paciente, HORARIO).id();

        service.cancelar(paciente.getLogin().getId(), id);

        assertThat(consultaRepository.findById(id)).isEmpty();
        assertThat(consultaRepository.findDaAgendaBetween(dentista.getId(), HORARIO.toLocalDate().atStartOfDay(),
                HORARIO.toLocalDate().plusDays(1).atStartOfDay())).isEmpty();
        assertThat(agendarComoPaciente(paciente, HORARIO).id()).isNotNull();
    }

    @Test
    void dentistaCancelaQualquerConsultaDaPropriaAgendaMasNaoDeOutroDentista() {
        Dentist a = novoDentista("Dra. Ana");
        Dentist b = novoDentista("Dr. Bruno");
        Patient paciente = novoPaciente("Maria", a.getConsultorio());
        Long doPaciente = agendarComoPaciente(paciente, HORARIO).id();
        Long marcada = agendarComoDentista(a, HORARIO.plusHours(1), "Sem conta").id();

        assertThatThrownBy(() -> service.cancelar(b.getLogin().getId(), doPaciente))
                .isInstanceOf(ConsultaAccessDeniedException.class);

        service.cancelar(a.getLogin().getId(), doPaciente);
        service.cancelar(a.getLogin().getId(), marcada);
        assertThat(consultaRepository.findById(doPaciente)).isEmpty();
        assertThat(consultaRepository.findById(marcada)).isEmpty();
    }

    @Test
    void pacienteNaoCancelaConsultaDeOutroNemAMarcadaPeloDentista() {
        Dentist dentista = novoDentista("Dra. Ana");
        Patient dono = novoPaciente("Dono", dentista.getConsultorio());
        Patient outro = novoPaciente("Outro", dentista.getConsultorio());
        Long id = agendarComoPaciente(dono, HORARIO).id();
        Long marcada = agendarComoDentista(dentista, HORARIO.plusHours(1), "Sem conta").id();

        assertThatThrownBy(() -> service.cancelar(outro.getLogin().getId(), id))
                .isInstanceOf(ConsultaAccessDeniedException.class);
        assertThatThrownBy(() -> service.cancelar(dono.getLogin().getId(), marcada))
                .isInstanceOf(ConsultaAccessDeniedException.class);
        assertThat(consultaRepository.existsById(id)).isTrue();
    }

    @Test
    void listagemRetornaSoAsConsultasDoPaciente() {
        Dentist dentista = novoDentista("Dra. Ana");
        Patient paciente = novoPaciente("Maria", dentista.getConsultorio());
        Patient outro = novoPaciente("Outro", dentista.getConsultorio());
        Long mantida = agendarComoPaciente(paciente, HORARIO.plusHours(1)).id();
        agendarComoPaciente(outro, HORARIO.plusHours(4));
        agendarComoDentista(dentista, HORARIO.plusHours(5), "Sem conta");

        assertThat(service.listar(paciente.getLogin().getId())).extracting(ConsultaResponse::id).containsExactly(mantida);
        assertThat(service.listar(dentista.getLogin().getId())).isEmpty();
    }

    private Consulta consulta(Dentist dentista, String paciente) {
        Consulta c = new Consulta();
        c.setDentista(dentista);
        c.setNomePaciente(paciente);
        c.setDataHora(HORARIO);
        c.setTipo("AVALIACAO");
        return c;
    }

}
