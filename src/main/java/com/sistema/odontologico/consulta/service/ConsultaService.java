package com.sistema.odontologico.consulta.service;

import com.sistema.odontologico.autenticacao.service.Perfil;
import com.sistema.odontologico.autenticacao.service.PerfilService;
import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consulta.dtos.ConsultaRequest;
import com.sistema.odontologico.consulta.dtos.ConsultaResponse;
import com.sistema.odontologico.consulta.dtos.DentistaResponse;
import com.sistema.odontologico.consulta.dtos.ProcedimentoResponse;
import com.sistema.odontologico.consulta.entity.Consulta;
import com.sistema.odontologico.consulta.exception.AgendaNaoPermitidaException;
import com.sistema.odontologico.consulta.exception.ConsultaAccessDeniedException;
import com.sistema.odontologico.consulta.exception.ConsultaNotFoundException;
import com.sistema.odontologico.consulta.exception.ConsultorioNaoSelecionadoException;
import com.sistema.odontologico.consulta.exception.HorarioIndisponivelException;
import com.sistema.odontologico.consulta.exception.TipoConsultaNaoPermitidaException;
import com.sistema.odontologico.consulta.repository.ConsultaRepository;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.dentista.repository.DentistRepository;
import com.sistema.odontologico.paciente.entity.Role;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Os métodos recebem o id do login (claim sub do token). O dono da agenda é sempre derivado dele:
 * dentista → ele mesmo; paciente → dentista do consultório do paciente.
 */
@Service
public class ConsultaService {

    private static final String HORARIO_UNICO = "uk_consulta_dentista_data_hora";

    private final ConsultaRepository consultaRepository;
    private final PerfilService perfilService;
    private final AgendaService agendaService;
    private final CatalogoProcedimentos catalogo;
    private final DentistRepository dentistRepository;

    public ConsultaService(
            ConsultaRepository consultaRepository,
            PerfilService perfilService,
            AgendaService agendaService,
            CatalogoProcedimentos catalogo,
            DentistRepository dentistRepository) {
        this.consultaRepository = consultaRepository;
        this.perfilService = perfilService;
        this.agendaService = agendaService;
        this.catalogo = catalogo;
        this.dentistRepository = dentistRepository;
    }

    /** Procedimentos que o usuário pode agendar: o dentista todos, o paciente só a avaliação. */
    @Transactional(readOnly = true)
    public List<ProcedimentoResponse> procedimentosDisponiveis(Long loginId) {
        if (perfilService.buscar(loginId).role() == Role.PACIENTE) {
            return catalogo.buscar(CatalogoProcedimentos.AVALIACAO).stream().toList();
        }
        return catalogo.todos();
    }

    /**
     * Duração usada para calcular horários livres. O paciente é sempre avaliação (mesmo que envie outro tipo);
     * sem tipo, avaliação; tipo fora do catálogo é erro 400 no campo {@code tipo}.
     */
    @Transactional(readOnly = true)
    public int duracaoParaHorarios(Long loginId, String tipo) {
        boolean paciente = perfilService.buscar(loginId).role() == Role.PACIENTE;
        String codigo = paciente || tipo == null || tipo.isBlank() ? CatalogoProcedimentos.AVALIACAO : tipo.trim();
        return catalogo.duracaoDe(codigo);
    }

    /**
     * Id do dentista dono da agenda usada pelo usuário (disponibilidade, horários e agenda do dia).
     * Dentista: sempre a própria. Paciente: o dentista escolhido, que precisa ser do seu consultório; se não
     * escolheu e o consultório só tem um dentista, é ele.
     */
    @Transactional(readOnly = true)
    public Long dentistaDaAgenda(Long loginId, Long dentistaEscolhido) {
        return donoDaAgenda(perfilService.buscar(loginId), dentistaEscolhido).getId();
    }

    /** Dentistas do consultório do paciente, para ele escolher com quem agendar. */
    @Transactional(readOnly = true)
    public List<DentistaResponse> dentistasDoConsultorio(Long loginId) {
        Perfil perfil = perfilService.buscar(loginId);
        if (perfil.paciente() == null) {
            throw new AgendaNaoPermitidaException();
        }
        if (perfil.paciente().getConsultorio() == null) {
            throw new ConsultorioNaoSelecionadoException();
        }
        return perfil.dentistasDoConsultorio().stream().map(DentistaResponse::from).toList();
    }

    @Transactional
    public ConsultaResponse criar(Long loginId, ConsultaRequest dados) {
        Perfil perfil = perfilService.buscar(loginId);

        // A regra vale no servidor: o frontend só esconde a opção. Vem antes de qualquer consulta de horários
        if (perfil.role() == Role.PACIENTE && !CatalogoProcedimentos.AVALIACAO.equals(dados.tipo())) {
            throw new TipoConsultaNaoPermitidaException();
        }
        Dentist dono = donoDaAgenda(perfil, dados.dentistaId());
        String tipo = dados.tipo().trim();
        int duracao = catalogo.duracaoDe(tipo); // snapshot: mudar o catálogo depois não altera esta consulta

        // Dentista informa o paciente por nome; paciente com conta é sempre ele mesmo
        String nomePaciente;
        if (perfil.role() == Role.DENTISTA) {
            nomePaciente = normalizar(dados.nomePaciente());
            if (nomePaciente == null) {
                throw new CamposInvalidosException("nomePaciente", "Informe o nome do paciente.");
            }
        } else {
            nomePaciente = perfil.paciente().getNome();
        }

        // Agenda de minuto em minuto: descarta segundos para o conflito de horário ser exato
        var dataHora = dados.dataHora().truncatedTo(ChronoUnit.MINUTES);

        // O servidor revalida tudo: o que o frontend mostrou pode ter mudado desde então
        agendaService.validarHorario(dataHora, duracao);

        // Serializa os agendamentos desta agenda: sem a trava, duas requisições poderiam passar juntas pela
        // checagem de sobreposição (a unicidade de data_hora só pega o mesmo início exato)
        dentistRepository.findByIdForUpdate(dono.getId());
        verificarSobreposicao(dono.getId(), dataHora, duracao);

        Consulta consulta = new Consulta();
        consulta.setDentista(dono);
        consulta.setPaciente(perfil.role() == Role.PACIENTE ? perfil.paciente() : null);
        consulta.setNomePaciente(nomePaciente);
        consulta.setDataHora(dataHora);
        consulta.setTipo(tipo);
        consulta.setDuracaoMinutos(duracao);
        consulta.setObservacoes(normalizar(dados.observacoes()));

        try {
            return ConsultaResponse.from(consultaRepository.saveAndFlush(consulta));
        } catch (DataIntegrityViolationException e) {
            // Só a constraint do horário significa "reservado por outra requisição"; qualquer outra
            // violação (ex.: coluna antiga NOT NULL) é erro real e não pode virar "horário indisponível"
            if (!violouUnicidadeDoHorario(e)) {
                throw e;
            }
            throw new HorarioIndisponivelException();
        }
    }

    /** Conflito quando [início, fim) cruza outra consulta da agenda; encostar fim com início é permitido. */
    private void verificarSobreposicao(Long dentistaId, LocalDateTime inicio, int duracao) {
        LocalDateTime fim = inicio.plusMinutes(duracao);
        List<Consulta> doDia = consultaRepository.findDaAgendaBetween(
                dentistaId, inicio.toLocalDate().atStartOfDay(), inicio.toLocalDate().plusDays(1).atStartOfDay());

        boolean sobrepoe = false;
        for (Consulta existente : doDia) {
            LocalDateTime existenteFim = existente.getDataHora().plusMinutes(existente.getDuracaoMinutos());
            if (existente.getDataHora().isBefore(fim) && existenteFim.isAfter(inicio)) {
                if (!existente.getDataHora().isAfter(inicio)) {
                    throw new HorarioIndisponivelException(); // o início cai dentro de outra consulta
                }
                sobrepoe = true;
            }
        }
        if (sobrepoe) {
            throw HorarioIndisponivelException.naoCabe(); // o início está livre, mas o fim invade a seguinte
        }
    }

    /** Consultas que o próprio paciente agendou; o dentista vê a agenda por dia (AgendaService). */
    @Transactional(readOnly = true)
    public List<ConsultaResponse> listar(Long loginId) {
        Perfil perfil = perfilService.buscar(loginId);
        if (perfil.paciente() == null) {
            return List.of();
        }
        return consultaRepository.findByPacienteIdOrderByDataHoraAsc(perfil.paciente().getId()).stream()
                .map(ConsultaResponse::from)
                .toList();
    }

    /**
     * Cancelar = excluir de vez. O paciente cancela as que ele agendou; o dentista, qualquer uma da
     * própria agenda (as que ele marca não têm paciente com conta).
     */
    @Transactional
    public void cancelar(Long loginId, Long consultaId) {
        Perfil perfil = perfilService.buscar(loginId);
        Consulta consulta = consultaRepository.findById(consultaId)
                .orElseThrow(() -> new ConsultaNotFoundException(consultaId));

        if (!podeCancelar(perfil, consulta)) {
            throw new ConsultaAccessDeniedException();
        }

        consultaRepository.delete(consulta);
    }

    private boolean podeCancelar(Perfil perfil, Consulta consulta) {
        if (perfil.role() == Role.DENTISTA && perfil.dentista() != null) {
            return consulta.getDentista().getId().equals(perfil.dentista().getId());
        }
        if (perfil.role() == Role.PACIENTE && perfil.paciente() != null && consulta.getPaciente() != null) {
            return consulta.getPaciente().getId().equals(perfil.paciente().getId());
        }
        return false;
    }

    private Dentist donoDaAgenda(Perfil perfil, Long dentistaEscolhido) {
        if (perfil.role() == Role.DENTISTA && perfil.dentista() != null) {
            return perfil.dentista(); // o dentista nunca agenda na agenda de outro
        }
        if (perfil.role() != Role.PACIENTE || perfil.paciente() == null) {
            throw new AgendaNaoPermitidaException();
        }
        if (perfil.paciente().getConsultorio() == null) {
            throw new ConsultorioNaoSelecionadoException();
        }

        List<Dentist> opcoes = perfil.dentistasDoConsultorio();
        if (dentistaEscolhido != null) {
            return opcoes.stream().filter(d -> d.getId().equals(dentistaEscolhido)).findFirst()
                    .orElseThrow(() -> new CamposInvalidosException(
                            "dentistaId", "Escolha um dentista do seu consultório."));
        }
        if (opcoes.size() == 1) {
            return opcoes.get(0);
        }
        if (opcoes.isEmpty()) {
            throw new AgendaNaoPermitidaException();
        }
        throw new CamposInvalidosException("dentistaId", "Escolha o dentista.");
    }

    private boolean violouUnicidadeDoHorario(DataIntegrityViolationException e) {
        String detalhe = String.valueOf(e.getMostSpecificCause().getMessage());
        return detalhe.contains(HORARIO_UNICO);
    }

    private String normalizar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }
}
