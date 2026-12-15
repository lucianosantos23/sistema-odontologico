package com.sistema.odontologico.consulta.service;

import com.sistema.odontologico.consulta.CatalogoDeTeste;
import com.sistema.odontologico.consulta.config.AgendaProperties;
import com.sistema.odontologico.consulta.dtos.AgendaDiaResponse;
import com.sistema.odontologico.consulta.dtos.AgendaItemResponse;
import com.sistema.odontologico.consulta.dtos.AgendaSemanaResponse;
import com.sistema.odontologico.consulta.dtos.DiaDisponibilidadeResponse;
import com.sistema.odontologico.consulta.dtos.PeriodoResponse;
import com.sistema.odontologico.consulta.entity.Consulta;
import com.sistema.odontologico.consulta.exception.HorarioInvalidoException;
import com.sistema.odontologico.consulta.repository.ConsultaRepository;
import com.sistema.odontologico.consulta.repository.Ocupacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgendaServiceTest {

    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    /** Segunda-feira, 26/10/2026, 10:20 (horário de Brasília); a antecedência mínima de 60 min leva a 11:20. */
    private static final Clock RELOGIO = Clock.fixed(
            LocalDateTime.of(2026, 10, 26, 10, 20).atZone(ZONA).toInstant(), ZONA);
    private static final LocalDate HOJE = LocalDate.of(2026, 10, 26);
    private static final LocalDate SEGUNDA_FUTURA = LocalDate.of(2026, 11, 9);
    private static final LocalDate TERCA_FUTURA = LocalDate.of(2026, 11, 10);
    private static final LocalDate SABADO = LocalDate.of(2026, 11, 7);
    private static final LocalDate DOMINGO = LocalDate.of(2026, 11, 8);

    private static final Long DENTISTA = 3L;

    private ConsultaRepository repository;
    private AgendaProperties properties;
    private AgendaService service;

    @BeforeEach
    void setUp() {
        repository = mock(ConsultaRepository.class);
        when(repository.findOcupacoesBetween(any(), any(), any())).thenReturn(List.of());
        when(repository.findDaAgendaBetween(any(), any(), any())).thenReturn(List.of());

        properties = new AgendaProperties();
        for (DayOfWeek dia : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
            properties.getExpediente().put(dia, "08:00-18:00");
        }
        properties.getExpediente().put(DayOfWeek.SATURDAY, "08:00-12:00");
        service = novoServico();
    }

    private AgendaService novoServico() {
        return new AgendaService(repository, properties, RELOGIO, CatalogoDeTeste.catalogo(properties));
    }

    private static LocalTime h(String hora) {
        return LocalTime.parse(hora);
    }

    private Consulta consultaAs(LocalDate dia, String hora, int minutos, String paciente, String tipo) {
        Consulta c = new Consulta();
        c.setId(1L);
        c.setNomePaciente(paciente);
        c.setDataHora(dia.atTime(h(hora)));
        c.setDuracaoMinutos(minutos);
        c.setTipo(tipo);
        return c;
    }

    private void consultas(Consulta... consultas) {
        when(repository.findDaAgendaBetween(any(), any(), any())).thenReturn(List.of(consultas));
        when(repository.findOcupacoesBetween(any(), any(), any())).thenReturn(
                List.of(consultas).stream().map(c -> new Ocupacao(c.getDataHora(), c.getDuracaoMinutos())).toList());
    }

    private static AgendaItemResponse item(AgendaDiaResponse dia, String hora) {
        return dia.itens().stream().filter(i -> i.hora().equals(hora)).findFirst().orElse(null);
    }

    private static List<String> horas(AgendaDiaResponse dia) {
        return dia.itens().stream().map(AgendaItemResponse::hora).toList();
    }

    // ---- agenda do dia ----

    @Test
    void agendaDoDiaTrazPeriodosPassoEUmItemPorInicioDaGrade() {
        AgendaDiaResponse agenda = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);

        assertThat(agenda.fechado()).isFalse();
        assertThat(agenda.passoMinutos()).isEqualTo(10);
        assertThat(agenda.periodos()).containsExactly(
                new PeriodoResponse("08:00", "12:00"), new PeriodoResponse("13:00", "18:00"));
        assertThat(agenda.itens()).hasSize(24 + 30);
        assertThat(horas(agenda)).isSorted().startsWith("08:00", "08:10", "08:20")
                .contains("11:50", "13:00", "17:50").doesNotContain("12:00", "12:30", "18:00");
        assertThat(agenda.itens()).allMatch(i -> i.consultaId() == null && i.minutosLivres() != null);
    }

    @Test
    void consultaOcupaOSeuTempoEOsInicioCobertosNaoGeramItem() {
        consultas(consultaAs(SEGUNDA_FUTURA, "09:00", 40, "Maria", "CANAL"));

        AgendaDiaResponse agenda = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);

        AgendaItemResponse ocupado = item(agenda, "09:00");
        assertThat(ocupado.nomePaciente()).isEqualTo("Maria");
        assertThat(ocupado.tipo()).isEqualTo("CANAL");
        assertThat(ocupado.duracaoMinutos()).isEqualTo(40);
        assertThat(ocupado.minutosLivres()).isNull();
        assertThat(ocupado.agendavel()).isNull();
        assertThat(horas(agenda)).doesNotContain("09:10", "09:20", "09:30").contains("08:50", "09:40");
        assertThat(agenda.itens()).hasSize(54 - 3);
    }

    @Test
    void minutosLivresVaoAteAProximaConsultaEAteOFimDoPeriodo() {
        consultas(consultaAs(SEGUNDA_FUTURA, "09:00", 40, "Maria", "CANAL"));

        AgendaDiaResponse agenda = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);

        assertThat(item(agenda, "08:00").minutosLivres()).isEqualTo(60);
        assertThat(item(agenda, "08:50").minutosLivres()).isEqualTo(10);
        assertThat(item(agenda, "09:40").minutosLivres()).isEqualTo(140); // até o fim do período da manhã
        assertThat(item(agenda, "11:50").minutosLivres()).isEqualTo(10);
        assertThat(item(agenda, "13:00").minutosLivres()).isEqualTo(300);
    }

    @Test
    void agendavelExigeAntecedenciaEMinutosParaOMenorProcedimento() {
        consultas(consultaAs(SEGUNDA_FUTURA, "09:00", 40, "Maria", "CANAL"));

        AgendaDiaResponse agenda = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);

        assertThat(item(agenda, "08:30").agendavel()).isTrue(); // 30 min livres
        assertThat(item(agenda, "08:40").agendavel()).isTrue(); // 20 min livres: cabe a avaliação
        assertThat(item(agenda, "08:50").agendavel()).isFalse(); // só 10 min
        assertThat(item(agenda, "11:50").agendavel()).isFalse(); // só 10 min até o almoço
    }

    @Test
    void agendavelEhFalsoNoPassadoEDentroDaAntecedenciaMinima() {
        AgendaDiaResponse hoje = service.agendaDoDia(DENTISTA, HOJE);

        assertThat(item(hoje, "08:00").agendavel()).isFalse(); // já passou
        assertThat(item(hoje, "11:10").agendavel()).isFalse(); // dentro dos 60 min (agora 10:20)
        assertThat(item(hoje, "11:20").agendavel()).isTrue();
        assertThat(item(hoje, "17:00").agendavel()).isTrue();
    }

    @Test
    void agendaDoDiaNaoFiltraHorariosPassados() {
        assertThat(service.agendaDoDia(DENTISTA, HOJE.minusDays(7)).itens()).hasSize(54);
    }

    @Test
    void consultaLegadaDe30MinutosOcupaTrintaMinutos() {
        consultas(consultaAs(SEGUNDA_FUTURA, "09:00", Consulta.DURACAO_PADRAO_MINUTOS, "Antiga", "LIMPEZA"));

        AgendaDiaResponse agenda = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);

        assertThat(horas(agenda)).doesNotContain("09:10", "09:20").contains("09:00", "09:30");
        assertThat(item(agenda, "09:00").duracaoMinutos()).isEqualTo(30);
    }

    @Test
    void consultaForaDaGradeAparecePeloInicioEEscondeOsInicioCobertos() {
        consultas(consultaAs(SEGUNDA_FUTURA, "08:05", 30, "Fora da grade", "LIMPEZA"));

        AgendaDiaResponse agenda = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);

        assertThat(item(agenda, "08:05").nomePaciente()).isEqualTo("Fora da grade");
        assertThat(item(agenda, "08:00").minutosLivres()).isEqualTo(5);
        assertThat(horas(agenda)).doesNotContain("08:10", "08:20", "08:30").contains("08:40");
        assertThat(horas(agenda)).isSorted();
    }

    @Test
    void consultaForaDoExpedienteSempreAparece() {
        consultas(consultaAs(SEGUNDA_FUTURA, "07:00", 30, "Cedo", "LIMPEZA"));

        AgendaDiaResponse agenda = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);

        assertThat(horas(agenda)).startsWith("07:00", "08:00");
    }

    @Test
    void diaSemExpedienteEFeriadoSaoFechadosMasMostramConsultasExistentes() {
        properties.setFeriados(List.of(SEGUNDA_FUTURA));
        service = novoServico();

        AgendaDiaResponse domingo = service.agendaDoDia(DENTISTA, DOMINGO);
        AgendaDiaResponse feriado = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);
        assertThat(domingo.fechado()).isTrue();
        assertThat(domingo.periodos()).isEmpty();
        assertThat(domingo.itens()).isEmpty();
        assertThat(feriado.fechado()).isTrue();

        consultas(consultaAs(SEGUNDA_FUTURA, "10:00", 20, "Legado", "AVALIACAO"));
        AgendaDiaResponse comConsulta = service.agendaDoDia(DENTISTA, SEGUNDA_FUTURA);
        assertThat(comConsulta.fechado()).isFalse();
        assertThat(comConsulta.itens()).extracting(AgendaItemResponse::nomePaciente).containsExactly("Legado");
    }

    @Test
    void sabadoTemApenasOPeriodoDaManha() {
        AgendaDiaResponse agenda = service.agendaDoDia(DENTISTA, SABADO);

        assertThat(agenda.periodos()).containsExactly(new PeriodoResponse("08:00", "12:00"));
        assertThat(agenda.itens()).hasSize(24);
    }

    // ---- semana ----

    @Test
    void agendaDaSemanaDevolveSegundaASextaAPartirDeQualquerDiaDaSemana() {
        LocalDate segunda = LocalDate.of(2026, 11, 2);
        for (LocalDate qualquer : List.of(segunda, LocalDate.of(2026, 11, 4), LocalDate.of(2026, 11, 6), SABADO, DOMINGO)) {
            AgendaSemanaResponse semana = service.agendaDaSemana(DENTISTA, qualquer);

            assertThat(semana.inicio()).isEqualTo(segunda);
            assertThat(semana.fim()).isEqualTo(segunda.plusDays(4));
            assertThat(semana.passoMinutos()).isEqualTo(10);
            assertThat(semana.dias()).extracting(AgendaDiaResponse::data)
                    .containsExactly(segunda, segunda.plusDays(1), segunda.plusDays(2), segunda.plusDays(3), segunda.plusDays(4));
            assertThat(semana.dias()).allMatch(d -> d.passoMinutos() == null);
        }
    }

    @Test
    void agendaDaSemanaFazUmaUnicaConsultaAoRepositorioEAgrupaPorDia() {
        LocalDate segunda = LocalDate.of(2026, 11, 2);
        consultas(
                consultaAs(segunda, "09:00", 20, "Maria", "AVALIACAO"),
                consultaAs(segunda.plusDays(2), "10:00", 40, "Joao", "CANAL"));

        AgendaSemanaResponse semana = service.agendaDaSemana(DENTISTA, segunda);

        verify(repository, times(1)).findDaAgendaBetween(
                DENTISTA, segunda.atStartOfDay(), segunda.plusDays(5).atStartOfDay());
        assertThat(semana.dias().get(0).itens()).extracting(AgendaItemResponse::nomePaciente).contains("Maria");
        assertThat(semana.dias().get(1).itens()).extracting(AgendaItemResponse::nomePaciente).containsOnlyNulls();
        assertThat(semana.dias().get(2).itens()).extracting(AgendaItemResponse::nomePaciente).contains("Joao");
    }

    @Test
    void agendaDaSemanaMarcaFeriadoEDiaFechadoEIncluiConsultaForaDeSlot() {
        LocalDate segunda = LocalDate.of(2026, 11, 2);
        properties.setFeriados(List.of(segunda.plusDays(1)));
        properties.getExpediente().remove(DayOfWeek.WEDNESDAY);
        consultas(consultaAs(segunda.plusDays(3), "07:10", 20, "Fora", "AVALIACAO"));
        service = novoServico();

        AgendaSemanaResponse semana = service.agendaDaSemana(DENTISTA, segunda);

        assertThat(semana.dias().get(1).fechado()).isTrue();
        assertThat(semana.dias().get(2).fechado()).isTrue();
        assertThat(semana.dias().get(3).fechado()).isFalse();
        assertThat(horas(semana.dias().get(3))).contains("07:10");
    }

    // ---- horários e disponibilidade por procedimento ----

    @Test
    void horariosLivresDependemDaDuracaoDoProcedimento() {
        List<LocalTime> avaliacao = service.horariosLivres(DENTISTA, SEGUNDA_FUTURA, 20);
        List<LocalTime> canal = service.horariosLivres(DENTISTA, SEGUNDA_FUTURA, 40);

        assertThat(avaliacao).hasSize(23 + 29).contains(h("11:40"), h("17:40")).doesNotContain(h("12:00"), h("12:50"), h("17:50"));
        assertThat(canal).hasSize(21 + 27).contains(h("11:20"), h("17:20")).doesNotContain(h("11:30"), h("11:40"), h("17:30"));
    }

    @Test
    void horariosLivresRespeitamAsConsultasExistentes() {
        consultas(consultaAs(SEGUNDA_FUTURA, "09:00", 40, "Maria", "CANAL"));

        assertThat(service.horariosLivres(DENTISTA, SEGUNDA_FUTURA, 20))
                .contains(h("08:40"), h("09:40")).doesNotContain(h("08:50"), h("09:00"), h("09:30"));
        assertThat(service.horariosLivres(DENTISTA, SEGUNDA_FUTURA, 40))
                .contains(h("08:20"), h("09:40")).doesNotContain(h("08:30"), h("08:40"), h("09:10"));
    }

    @Test
    void horariosLivresDoDiaNaoIncluemOQueJaPassouNemAAntecedencia() {
        List<LocalTime> hoje = service.horariosLivres(DENTISTA, HOJE, 20);

        assertThat(hoje).startsWith(h("11:20")).doesNotContain(h("11:10"), h("08:00"));
    }

    @Test
    void horariosLivresDeFeriadoEDomingoSaoVazios() {
        properties.setFeriados(List.of(SEGUNDA_FUTURA));
        service = novoServico();

        assertThat(service.horariosLivres(DENTISTA, SEGUNDA_FUTURA, 20)).isEmpty();
        assertThat(service.horariosLivres(DENTISTA, DOMINGO, 20)).isEmpty();
    }

    @Test
    void disponibilidadeDependeDoProcedimento() {
        properties.getExpediente().put(DayOfWeek.TUESDAY, "08:00-09:00");
        service = novoServico();
        // sobram 08:00–08:20 e 08:40–09:00: cabe avaliação (20), não cabe canal (40)
        when(repository.findOcupacoesBetween(any(), any(), any()))
                .thenReturn(List.of(new Ocupacao(TERCA_FUTURA.atTime(8, 20), 20)));

        Map<LocalDate, Boolean> avaliacao = disponibilidade(20);
        Map<LocalDate, Boolean> canal = disponibilidade(40);

        assertThat(avaliacao.get(TERCA_FUTURA)).isTrue();
        assertThat(canal.get(TERCA_FUTURA)).isFalse();
        assertThat(canal.get(SEGUNDA_FUTURA)).isTrue();
        assertThat(avaliacao.get(DOMINGO)).isFalse();
        assertThat(avaliacao).hasSize(30);
    }

    private Map<LocalDate, Boolean> disponibilidade(int minutos) {
        return service.disponibilidade(DENTISTA, YearMonth.of(2026, 11), minutos).stream()
                .collect(java.util.stream.Collectors.toMap(
                        DiaDisponibilidadeResponse::data, DiaDisponibilidadeResponse::temHorarios));
    }

    @Test
    void disponibilidadeFazUmaUnicaConsultaAoRepositorio() {
        service.disponibilidade(DENTISTA, YearMonth.of(2026, 11), 20);

        verify(repository, times(1)).findOcupacoesBetween(any(), any(), any());
    }

    // ---- validarHorario ----

    @Test
    void validarHorarioAceitaInicioDaGradeQueCabeNoPeriodo() {
        assertThatCode(() -> service.validarHorario(SEGUNDA_FUTURA.atTime(8, 0), 40)).doesNotThrowAnyException();
        assertThatCode(() -> service.validarHorario(SEGUNDA_FUTURA.atTime(11, 40), 20)).doesNotThrowAnyException();
        assertThatCode(() -> service.validarHorario(SEGUNDA_FUTURA.atTime(17, 40), 20)).doesNotThrowAnyException();
        assertThatCode(() -> service.validarHorario(SEGUNDA_FUTURA.atTime(13, 10), 40)).doesNotThrowAnyException();
    }

    @Test
    void validarHorarioRejeitaForaDaGradeAlmocoFimDoExpedienteEPassado() {
        assertThatThrownBy(() -> service.validarHorario(SEGUNDA_FUTURA.atTime(8, 5), 20))
                .isInstanceOf(HorarioInvalidoException.class); // fora da grade de 10 min
        assertThatThrownBy(() -> service.validarHorario(SEGUNDA_FUTURA.atTime(11, 40), 40))
                .isInstanceOf(HorarioInvalidoException.class); // atravessa o almoço
        assertThatThrownBy(() -> service.validarHorario(SEGUNDA_FUTURA.atTime(17, 30), 40))
                .isInstanceOf(HorarioInvalidoException.class); // passa do fim do expediente
        assertThatThrownBy(() -> service.validarHorario(SEGUNDA_FUTURA.atTime(12, 30), 20))
                .isInstanceOf(HorarioInvalidoException.class); // no almoço
        assertThatThrownBy(() -> service.validarHorario(HOJE.atTime(9, 0), 20))
                .isInstanceOf(HorarioInvalidoException.class); // passado
        assertThatThrownBy(() -> service.validarHorario(HOJE.atTime(11, 10), 20))
                .isInstanceOf(HorarioInvalidoException.class); // dentro da antecedência
        assertThatThrownBy(() -> service.validarHorario(DOMINGO.atTime(9, 0), 20))
                .isInstanceOf(HorarioInvalidoException.class); // fechado
    }

    @Test
    void validarHorarioEHorariosLivresUsamAMesmaRegra() {
        for (int minutos : List.of(20, 30, 40)) {
            List<LocalTime> livres = service.horariosLivres(DENTISTA, HOJE, minutos);
            for (int m = 7 * 60; m < 19 * 60; m += 5) {
                LocalTime hora = LocalTime.of(m / 60, m % 60);
                boolean aceito = aceita(HOJE.atTime(hora), minutos);
                assertThat(livres.contains(hora)).as("%s com %d min", hora, minutos).isEqualTo(aceito);
            }
        }
    }

    @Test
    void itemAgendavelDaAgendaPodeSerValidadoComOMenorProcedimento() {
        AgendaDiaResponse hoje = service.agendaDoDia(DENTISTA, HOJE);
        for (AgendaItemResponse item : hoje.itens()) {
            if (item.agendavel()) {
                assertThat(aceita(HOJE.atTime(h(item.hora())), 20)).as(item.hora()).isTrue();
            }
        }
    }

    private boolean aceita(LocalDateTime dataHora, int minutos) {
        try {
            service.validarHorario(dataHora, minutos);
            return true;
        } catch (HorarioInvalidoException e) {
            return false;
        }
    }

    // ---- configuração ----

    @Test
    void expedienteInvalidoFalhaNaInicializacao() {
        properties.getExpediente().put(DayOfWeek.MONDAY, "18:00-08:00");
        assertThatThrownBy(this::novoServico).isInstanceOf(IllegalStateException.class).hasMessageContaining("MONDAY");

        properties.getExpediente().put(DayOfWeek.MONDAY, "oito às seis");
        assertThatThrownBy(this::novoServico).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void passoZeroOuNegativoFalhaNaInicializacao() {
        properties.setPassoMinutos(0);
        assertThatThrownBy(() -> new AgendaService(repository, properties, RELOGIO, CatalogoDeTeste.catalogo()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("passo-minutos");
    }

    @Test
    void procedimentoMaiorQueAMaiorJanelaDeTrabalhoFalhaNaInicializacao() {
        properties.getExpediente().clear();
        properties.getExpediente().put(DayOfWeek.MONDAY, "08:00-08:30"); // janela de 30 min; o canal tem 40
        assertThatThrownBy(this::novoServico)
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("maior janela");
    }
}
