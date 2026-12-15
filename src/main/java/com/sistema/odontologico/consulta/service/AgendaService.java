package com.sistema.odontologico.consulta.service;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Regras da agenda: períodos de trabalho (expediente sem almoço), horários de início (grade do passo) e quais
 * deles comportam um procedimento de determinada duração.
 */
@Service
public class AgendaService {

    /** Semana exibida na agenda do dentista; para incluir o sábado, basta DIAS_NA_SEMANA = 6. */
    static final DayOfWeek PRIMEIRO_DIA_DA_SEMANA = DayOfWeek.MONDAY;
    static final int DIAS_NA_SEMANA = 5;

    /** Janela contínua [inicio, fim) de trabalho. */
    private record Janela(LocalTime inicio, LocalTime fim) {
        int minutosInicio() {
            return inicio.toSecondOfDay() / 60;
        }

        int minutosFim() {
            return fim.toSecondOfDay() / 60;
        }
    }

    private final ConsultaRepository consultaRepository;
    private final AgendaProperties properties;
    private final Clock clock;
    private final CatalogoProcedimentos catalogo;
    private final Map<DayOfWeek, Janela> expediente = new EnumMap<>(DayOfWeek.class);

    public AgendaService(
            ConsultaRepository consultaRepository,
            AgendaProperties properties,
            Clock clock,
            CatalogoProcedimentos catalogo) {
        this.consultaRepository = consultaRepository;
        this.properties = properties;
        this.clock = clock;
        this.catalogo = catalogo;

        if (properties.getPassoMinutos() <= 0) {
            throw new IllegalStateException("app.agenda.passo-minutos deve ser maior que zero.");
        }
        // Valida o expediente na inicialização, em vez de falhar na primeira requisição
        properties.getExpediente().forEach((dia, texto) -> expediente.put(dia, interpretar(dia, texto)));

        int maiorPeriodo = expediente.values().stream()
                .flatMap(janela -> periodosDe(janela).stream())
                .mapToInt(p -> p.minutosFim() - p.minutosInicio())
                .max().orElse(0);
        if (catalogo.maiorDuracao() > maiorPeriodo) {
            throw new IllegalStateException("Há procedimento maior que a maior janela contínua de trabalho ("
                    + maiorPeriodo + " min). Reduza os minutos em procedimentos.yml ou amplie o expediente.");
        }
    }

    /** Inícios livres (ordenados) de um dia em que um procedimento de {@code minutos} cabe. */
    @Transactional(readOnly = true)
    public List<LocalTime> horariosLivres(Long dentistaId, LocalDate data, int minutos) {
        List<Ocupacao> ocupacoes = consultaRepository.findOcupacoesBetween(
                dentistaId, data.atStartOfDay(), data.plusDays(1).atStartOfDay());
        return iniciosLivres(data, minutos, ocupacoes);
    }

    /** Todos os dias do mês, indicando se há ao menos um início livre para o procedimento (uma consulta ao banco). */
    @Transactional(readOnly = true)
    public List<DiaDisponibilidadeResponse> disponibilidade(Long dentistaId, YearMonth mes, int minutos) {
        Map<LocalDate, List<Ocupacao>> ocupadosPorDia = new HashMap<>();
        consultaRepository.findOcupacoesBetween(
                        dentistaId, mes.atDay(1).atStartOfDay(), mes.plusMonths(1).atDay(1).atStartOfDay())
                .forEach(o -> ocupadosPorDia.computeIfAbsent(o.dataHora().toLocalDate(), d -> new ArrayList<>()).add(o));

        List<DiaDisponibilidadeResponse> dias = new ArrayList<>();
        for (int dia = 1; dia <= mes.lengthOfMonth(); dia++) {
            LocalDate data = mes.atDay(dia);
            boolean tem = !iniciosLivres(data, minutos, ocupadosPorDia.getOrDefault(data, List.of())).isEmpty();
            dias.add(new DiaDisponibilidadeResponse(data, tem));
        }
        return dias;
    }

    /**
     * Agenda do dentista num dia: sem filtrar horários passados. Consultas fora da grade ou do expediente
     * (dado legado ou expediente alterado) também aparecem, no horário em que começam.
     */
    @Transactional(readOnly = true)
    public AgendaDiaResponse agendaDoDia(Long dentistaId, LocalDate data) {
        List<Consulta> consultas = consultaRepository.findDaAgendaBetween(
                dentistaId, data.atStartOfDay(), data.plusDays(1).atStartOfDay());
        return montarDia(data, consultas, properties.getPassoMinutos());
    }

    /**
     * Agenda da semana (PRIMEIRO_DIA_DA_SEMANA + DIAS_NA_SEMANA dias) que contém a data, com uma única
     * consulta ao banco.
     */
    @Transactional(readOnly = true)
    public AgendaSemanaResponse agendaDaSemana(Long dentistaId, LocalDate data) {
        LocalDate inicio = data.with(TemporalAdjusters.previousOrSame(PRIMEIRO_DIA_DA_SEMANA));
        LocalDate fim = inicio.plusDays(DIAS_NA_SEMANA - 1);

        Map<LocalDate, List<Consulta>> porDia = new HashMap<>();
        consultaRepository.findDaAgendaBetween(dentistaId, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay())
                .forEach(consulta -> porDia
                        .computeIfAbsent(consulta.getDataHora().toLocalDate(), d -> new ArrayList<>())
                        .add(consulta));

        List<AgendaDiaResponse> dias = new ArrayList<>();
        for (int i = 0; i < DIAS_NA_SEMANA; i++) {
            LocalDate dia = inicio.plusDays(i);
            dias.add(montarDia(dia, porDia.getOrDefault(dia, List.of()), null));
        }
        return new AgendaSemanaResponse(inicio, fim, properties.getPassoMinutos(), dias);
    }

    private AgendaDiaResponse montarDia(LocalDate data, List<Consulta> consultas, Integer passoMinutos) {
        List<Janela> periodos = periodosDoDia(data);
        List<Ocupacao> ocupacoes = consultas.stream()
                .map(c -> new Ocupacao(c.getDataHora(), c.getDuracaoMinutos()))
                .toList();
        int menorDuracao = catalogo.menorDuracao();

        Map<LocalTime, AgendaItemResponse> itens = new TreeMap<>();
        for (Janela periodo : periodos) {
            for (LocalTime inicio : iniciosDe(periodo)) {
                LocalDateTime dataHora = data.atTime(inicio);
                if (emAndamento(dataHora, ocupacoes)) {
                    continue; // coberto por uma consulta: só aparece o bloco dela
                }
                int livres = minutosLivres(dataHora, data.atTime(periodo.fim()), ocupacoes);
                itens.put(inicio, AgendaItemResponse.livre(inicio, livres, !jaPassou(dataHora) && livres >= menorDuracao));
            }
        }
        consultas.forEach(c -> itens.put(c.getDataHora().toLocalTime(), AgendaItemResponse.ocupado(c)));

        List<PeriodoResponse> janelas = periodos.stream()
                .map(p -> new PeriodoResponse(p.inicio().toString(), p.fim().toString()))
                .toList();
        boolean fechado = periodos.isEmpty() && consultas.isEmpty();
        return new AgendaDiaResponse(data, passoMinutos, fechado, janelas, List.copyOf(itens.values()));
    }

    /**
     * Garante que um procedimento de {@code minutos} começando em {@code dataHora} cabe inteiro num período de
     * trabalho, em um início da grade, e respeita a antecedência mínima. Não confere outras consultas.
     */
    public void validarHorario(LocalDateTime dataHora, int minutos) {
        if (!cabeNoExpediente(dataHora, minutos)) {
            throw new HorarioInvalidoException();
        }
    }

    /** Regra única de horário válido: início da grade, dentro de um período, depois da antecedência mínima. */
    public boolean cabeNoExpediente(LocalDateTime dataHora, int minutos) {
        LocalTime hora = dataHora.toLocalTime();
        if (hora.getSecond() != 0 || hora.getNano() != 0 || jaPassou(dataHora)) {
            return false;
        }
        int inicio = hora.toSecondOfDay() / 60;
        return periodosDoDia(dataHora.toLocalDate()).stream().anyMatch(p ->
                inicio >= p.minutosInicio()
                        && inicio + minutos <= p.minutosFim()
                        && (inicio - p.minutosInicio()) % properties.getPassoMinutos() == 0);
    }

    private List<LocalTime> iniciosLivres(LocalDate data, int minutos, List<Ocupacao> ocupacoes) {
        List<LocalTime> livres = new ArrayList<>();
        for (Janela periodo : periodosDoDia(data)) {
            for (LocalTime inicio : iniciosDe(periodo)) {
                LocalDateTime dataHora = data.atTime(inicio);
                LocalDateTime fim = dataHora.plusMinutes(minutos);
                if (cabeNoExpediente(dataHora, minutos) && ocupacoes.stream().noneMatch(o -> o.sobrepoe(dataHora, fim))) {
                    livres.add(inicio);
                }
            }
        }
        return livres;
    }

    /** Horários de início da grade de um período: do começo dele, de passo em passo, enquanto couber um passo. */
    private List<LocalTime> iniciosDe(Janela periodo) {
        int passo = properties.getPassoMinutos();
        List<LocalTime> inicios = new ArrayList<>();
        for (int m = periodo.minutosInicio(); m + passo <= periodo.minutosFim(); m += passo) {
            inicios.add(LocalTime.ofSecondOfDay(m * 60L));
        }
        return inicios;
    }

    private boolean emAndamento(LocalDateTime dataHora, List<Ocupacao> ocupacoes) {
        return ocupacoes.stream().anyMatch(o -> !o.dataHora().isAfter(dataHora) && o.fim().isAfter(dataHora));
    }

    /** Minutos contíguos livres a partir de {@code dataHora}, até o fim do período ou a próxima consulta. */
    private int minutosLivres(LocalDateTime dataHora, LocalDateTime fimDoPeriodo, List<Ocupacao> ocupacoes) {
        LocalDateTime limite = fimDoPeriodo;
        for (Ocupacao o : ocupacoes) {
            if (o.dataHora().isAfter(dataHora) && o.dataHora().isBefore(limite)) {
                limite = o.dataHora();
            }
        }
        return (int) Duration.between(dataHora, limite).toMinutes();
    }

    private List<Janela> periodosDoDia(LocalDate data) {
        Janela janela = expediente.get(data.getDayOfWeek());
        if (janela == null || properties.getFeriados().contains(data)) {
            return List.of();
        }
        return periodosDe(janela);
    }

    /** Expediente menos o almoço: até dois períodos contínuos. */
    private List<Janela> periodosDe(Janela janela) {
        LocalTime almocoInicio = properties.getAlmocoInicio();
        LocalTime almocoFim = properties.getAlmocoFim();
        boolean temAlmoco = almocoInicio.isBefore(almocoFim)
                && almocoInicio.isBefore(janela.fim()) && almocoFim.isAfter(janela.inicio());
        if (!temAlmoco) {
            return List.of(janela);
        }
        List<Janela> periodos = new ArrayList<>();
        if (janela.inicio().isBefore(almocoInicio)) {
            periodos.add(new Janela(janela.inicio(), almocoInicio));
        }
        if (almocoFim.isBefore(janela.fim())) {
            periodos.add(new Janela(almocoFim, janela.fim()));
        }
        return periodos;
    }

    private boolean jaPassou(LocalDateTime dataHora) {
        return dataHora.isBefore(LocalDateTime.now(clock).plusMinutes(properties.getAntecedenciaMinutos()));
    }

    private Janela interpretar(DayOfWeek dia, String texto) {
        try {
            String[] partes = texto.trim().split("-");
            Janela janela = new Janela(LocalTime.parse(partes[0].trim()), LocalTime.parse(partes[1].trim()));
            if (partes.length != 2 || !janela.inicio().isBefore(janela.fim())) {
                throw new IllegalArgumentException();
            }
            return janela;
        } catch (RuntimeException e) {
            throw new IllegalStateException(
                    "app.agenda.expediente." + dia + " deve estar no formato HH:mm-HH:mm (início antes do fim).", e);
        }
    }
}
