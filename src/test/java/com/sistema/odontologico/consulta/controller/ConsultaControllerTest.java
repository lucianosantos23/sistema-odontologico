package com.sistema.odontologico.consulta.controller;

import com.sistema.odontologico.config.SecurityConfig;
import com.sistema.odontologico.consulta.dtos.AgendaDiaResponse;
import com.sistema.odontologico.consulta.dtos.AgendaItemResponse;
import com.sistema.odontologico.consulta.dtos.AgendaSemanaResponse;
import com.sistema.odontologico.consulta.dtos.PeriodoResponse;
import com.sistema.odontologico.consulta.dtos.ConsultaRequest;
import com.sistema.odontologico.consulta.dtos.ConsultaResponse;
import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consulta.exception.ConsultaAccessDeniedException;
import com.sistema.odontologico.consulta.exception.ConsultorioNaoSelecionadoException;
import com.sistema.odontologico.consulta.exception.ConsultaExceptionHandler;
import com.sistema.odontologico.consulta.exception.ConsultaNotFoundException;
import com.sistema.odontologico.consulta.exception.HorarioIndisponivelException;
import com.sistema.odontologico.consulta.dtos.DiaDisponibilidadeResponse;
import com.sistema.odontologico.consulta.exception.HorarioInvalidoException;
import com.sistema.odontologico.consulta.exception.TipoConsultaNaoPermitidaException;
import com.sistema.odontologico.consulta.service.AgendaService;
import com.sistema.odontologico.consulta.service.ConsultaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConsultaController.class)
@Import({SecurityConfig.class, ConsultaExceptionHandler.class})
class ConsultaControllerTest {

    private static final String ENDPOINT = "/api/consultas";
    private static final Long DENTISTA_ID = 90L;
    private static final LocalDateTime FUTURO = LocalDateTime.now().plusDays(5).withNano(0);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsultaService consultaService;

    @MockitoBean
    private AgendaService agendaService;

    @BeforeEach
    void dono() {
        // O dono da agenda é derivado do token no serviço; o controller só repassa o id
        when(consultaService.dentistaDaAgenda(anyLong(), any())).thenReturn(DENTISTA_ID);
        when(consultaService.duracaoParaHorarios(anyLong(), any())).thenReturn(20);
    }

    private RequestPostProcessor usuario() {
        return SecurityMockMvcRequestPostProcessors.jwt().jwt(jwt -> jwt.subject("7"));
    }

    private ConsultaResponse resposta() {
        return new ConsultaResponse(1L, FUTURO, "LIMPEZA", 30, null, null);
    }

    private String corpo(String dataHora, String tipo) {
        return """
                {"dataHora":"%s","tipo":"%s","observacoes":"teste"}
                """.formatted(dataHora, tipo);
    }

    @Test
    void deveExigirAutenticacao() throws Exception {
        mockMvc.perform(get(ENDPOINT)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON)
                .content(corpo(FUTURO.toString(), "LIMPEZA"))).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(ENDPOINT + "/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void deveCriarConsultaComPacienteDoToken() throws Exception {
        when(consultaService.criar(eq(7L), any(ConsultaRequest.class))).thenReturn(resposta());

        mockMvc.perform(post(ENDPOINT).with(usuario())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(FUTURO.toString(), "LIMPEZA")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.tipo").value("LIMPEZA"));
    }

    @Test
    void deveRetornar400ParaDataNoPassadoETipoAusente() throws Exception {
        mockMvc.perform(post(ENDPOINT).with(usuario())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dataHora":"2020-01-01T10:00:00"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.dataHora").exists())
                .andExpect(jsonPath("$.errors.tipo").exists());

        verify(consultaService, never()).criar(any(), any());
    }

    @Test
    void deveRetornar400ParaCorpoAusente() throws Exception {
        mockMvc.perform(post(ENDPOINT).with(usuario()).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar409ParaHorarioIndisponivel() throws Exception {
        when(consultaService.criar(eq(7L), any(ConsultaRequest.class)))
                .thenThrow(new HorarioIndisponivelException());

        mockMvc.perform(post(ENDPOINT).with(usuario())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(FUTURO.toString(), "CANAL")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Horário indisponível"));
    }

    @Test
    void deveListarConsultasDoUsuario() throws Exception {
        when(consultaService.listar(7L)).thenReturn(List.of(resposta()));

        mockMvc.perform(get(ENDPOINT).with(usuario()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].paciente").doesNotExist());
    }

    @Test
    void deveCancelarConsulta() throws Exception {

        mockMvc.perform(delete(ENDPOINT + "/1").with(usuario()))
                .andExpect(status().isNoContent());
        verify(consultaService).cancelar(7L, 1L);
    }

    @Test
    void deveRetornar404ParaConsultaInexistente() throws Exception {
        doThrow(new ConsultaNotFoundException(99L)).when(consultaService).cancelar(7L, 99L);

        mockMvc.perform(delete(ENDPOINT + "/99").with(usuario()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar403ParaConsultaDeOutroPaciente() throws Exception {
        doThrow(new ConsultaAccessDeniedException()).when(consultaService).cancelar(7L, 2L);

        mockMvc.perform(delete(ENDPOINT + "/2").with(usuario()))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornarDisponibilidadeDoMes() throws Exception {
        when(agendaService.disponibilidade(DENTISTA_ID, YearMonth.of(2026, 11), 20)).thenReturn(List.of(
                new DiaDisponibilidadeResponse(LocalDate.of(2026, 11, 1), false),
                new DiaDisponibilidadeResponse(LocalDate.of(2026, 11, 2), true)));

        mockMvc.perform(get(ENDPOINT + "/disponibilidade").param("mes", "2026-11").with(usuario()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].data").value("2026-11-01"))
                .andExpect(jsonPath("$[0].temHorarios").value(false))
                .andExpect(jsonPath("$[1].temHorarios").value(true));
    }

    @Test
    void deveRetornarHorariosLivresDoDia() throws Exception {
        when(agendaService.horariosLivres(DENTISTA_ID, LocalDate.of(2026, 11, 27), 20))
                .thenReturn(List.of(LocalTime.of(8, 0), LocalTime.of(8, 30)));

        mockMvc.perform(get(ENDPOINT + "/horarios").param("data", "2026-11-27").with(usuario()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("08:00"))
                .andExpect(jsonPath("$[1]").value("08:30"));
    }

    @Test
    void deveRetornar400ParaParametrosInvalidosOuAusentes() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/disponibilidade").param("mes", "novembro").with(usuario()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(ENDPOINT + "/horarios").with(usuario()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(ENDPOINT + "/horarios").param("data", "27/11/2026").with(usuario()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveExigirAutenticacaoNosEndpointsDeAgenda() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/disponibilidade").param("mes", "2026-11")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ENDPOINT + "/horarios").param("data", "2026-11-27")).andExpect(status().isUnauthorized());
    }

    private RequestPostProcessor comRole(String subject, String role) {
        return SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(jwt -> jwt.subject(subject))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void deveRetornar400ComErroPorCampoQuandoDentistaNaoInformaNomeDoPaciente() throws Exception {
        when(consultaService.criar(eq(9L), any(ConsultaRequest.class)))
                .thenThrow(new CamposInvalidosException("nomePaciente", "Informe o nome do paciente."));

        mockMvc.perform(post(ENDPOINT).with(comRole("9", "DENTISTA"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(FUTURO.toString(), "AVALIACAO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.nomePaciente").value("Informe o nome do paciente."));
    }

    @Test
    void deveRetornar400ParaNomeDoPacienteMuitoLongo() throws Exception {
        mockMvc.perform(post(ENDPOINT).with(comRole("9", "DENTISTA"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dataHora":"%s","tipo":"AVALIACAO","nomePaciente":"%s"}
                                """.formatted(FUTURO, "a".repeat(151))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.nomePaciente").exists());
    }

    @Test
    void deveRepassarONomeDoPacienteEUsarOLoginDoToken() throws Exception {
        when(consultaService.criar(eq(9L), any(ConsultaRequest.class))).thenReturn(resposta());

        mockMvc.perform(post(ENDPOINT).with(comRole("9", "DENTISTA"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dataHora":"%s","tipo":"CANAL","nomePaciente":"João Souza"}
                                """.formatted(FUTURO)))
                .andExpect(status().isCreated());
        verify(consultaService).criar(eq(9L), org.mockito.ArgumentMatchers.argThat(
                r -> "João Souza".equals(r.nomePaciente()) && "CANAL".equals(r.tipo())));
    }

    @Test
    void deveRetornar409ParaPacienteSemConsultorio() throws Exception {
        when(consultaService.dentistaDaAgenda(7L, null)).thenThrow(new ConsultorioNaoSelecionadoException());

        mockMvc.perform(get(ENDPOINT + "/horarios").param("data", "2026-11-27").with(comRole("7", "PACIENTE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Selecione seu consultório para agendar consultas."));
    }

    @Test
    void deveRetornar403ParaTipoNaoPermitidoAoPaciente() throws Exception {
        when(consultaService.criar(eq(7L), any(ConsultaRequest.class)))
                .thenThrow(new TipoConsultaNaoPermitidaException());

        mockMvc.perform(post(ENDPOINT).with(comRole("7", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(FUTURO.toString(), "LIMPEZA")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Pacientes só podem agendar avaliação."));
    }

    @Test
    void agendaDeveSerNegadaAoPacienteEExigirAutenticacao() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/agenda").param("data", "2026-11-27")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ENDPOINT + "/agenda").param("data", "2026-11-27").with(comRole("7", "PACIENTE")))
                .andExpect(status().isForbidden());
        verify(agendaService, never()).agendaDoDia(any(), any());
    }

    @Test
    void agendaDeveRetornarOsHorariosParaODentista() throws Exception {
        LocalDate dia = LocalDate.of(2026, 11, 27);
        when(agendaService.agendaDoDia(DENTISTA_ID, dia)).thenReturn(new AgendaDiaResponse(dia, 10, false, List.of(new PeriodoResponse("08:00", "12:00")), List.of(
                AgendaItemResponse.livre(LocalTime.of(8, 0), 30, true),
                new AgendaItemResponse("08:30", 5L, "Maria", "LIMPEZA", "dor", 30, null, null))));

        mockMvc.perform(get(ENDPOINT + "/agenda").param("data", "2026-11-27").with(comRole("9", "DENTISTA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("2026-11-27"))
                .andExpect(jsonPath("$.fechado").value(false))
                .andExpect(jsonPath("$.itens[0].hora").value("08:00"))
                .andExpect(jsonPath("$.itens[0].nomePaciente").doesNotExist())
                .andExpect(jsonPath("$.itens[0].agendavel").value(true))
                .andExpect(jsonPath("$.itens[1].agendavel").doesNotExist())
                .andExpect(jsonPath("$.itens[1].nomePaciente").value("Maria"))
                .andExpect(jsonPath("$.itens[1].tipo").value("LIMPEZA"))
                .andExpect(jsonPath("$.itens[1].email").doesNotExist());
    }

    @Test
    void agendaSemanaDeveSerNegadaAoPacienteEExigirAutenticacao() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/agenda/semana").param("data", "2026-11-27")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ENDPOINT + "/agenda/semana").param("data", "2026-11-27").with(comRole("7", "PACIENTE")))
                .andExpect(status().isForbidden());
        verify(agendaService, never()).agendaDaSemana(any(), any());
    }

    @Test
    void agendaSemanaDeveRetornarOsDiasParaODentistaEExigirData() throws Exception {
        LocalDate segunda = LocalDate.of(2026, 11, 23);
        LocalDate sexta = LocalDate.of(2026, 11, 27);
        when(agendaService.agendaDaSemana(DENTISTA_ID, sexta)).thenReturn(new AgendaSemanaResponse(segunda, sexta, 10,
                List.of(new AgendaDiaResponse(segunda, null, false, List.of(new PeriodoResponse("08:00", "12:00")),
                        List.of(AgendaItemResponse.livre(LocalTime.of(8, 0), 20, false))))));

        mockMvc.perform(get(ENDPOINT + "/agenda/semana").param("data", "2026-11-27").with(comRole("9", "DENTISTA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-11-23"))
                .andExpect(jsonPath("$.fim").value("2026-11-27"))
                .andExpect(jsonPath("$.passoMinutos").value(10))
                .andExpect(jsonPath("$.dias[0].periodos[0].inicio").value("08:00"))
                .andExpect(jsonPath("$.dias[0].itens[0].minutosLivres").value(20))
                .andExpect(jsonPath("$.dias[0].itens[0].agendavel").value(false));
        mockMvc.perform(get(ENDPOINT + "/agenda/semana").with(comRole("9", "DENTISTA")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void criarSemTipoOuComTipoLongoDemaisRetorna400ComErroNoCampo() throws Exception {
        for (String tipo : new String[]{"", "A".repeat(21)}) {
            mockMvc.perform(post(ENDPOINT).with(comRole("9", "DENTISTA"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpo(FUTURO.toString(), tipo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.tipo").exists());
        }
    }

    @Test
    void horariosRepassamOTipoEOPacienteNaoEscolheADuracao() throws Exception {
        when(consultaService.duracaoParaHorarios(9L, "CANAL")).thenReturn(40);
        when(agendaService.horariosLivres(DENTISTA_ID, LocalDate.of(2026, 11, 27), 40))
                .thenReturn(List.of(LocalTime.of(9, 0)));

        mockMvc.perform(get(ENDPOINT + "/horarios").param("data", "2026-11-27").param("tipo", "CANAL")
                        .with(comRole("9", "DENTISTA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("09:00"));
        verify(consultaService).duracaoParaHorarios(9L, "CANAL");
    }

    @Test
    void tipoDesconhecidoNosHorariosViraErro400NoCampo() throws Exception {
        when(consultaService.duracaoParaHorarios(9L, "XYZ"))
                .thenThrow(new CamposInvalidosException("tipo", "Procedimento inválido."));

        mockMvc.perform(get(ENDPOINT + "/horarios").param("data", "2026-11-27").param("tipo", "XYZ")
                        .with(comRole("9", "DENTISTA")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tipo").exists());
    }

    @Test
    void deveRepassarODentistaEscolhidoPeloPacienteNosHorariosEDisponibilidade() throws Exception {
        when(consultaService.dentistaDaAgenda(7L, 91L)).thenReturn(91L);
        when(agendaService.horariosLivres(91L, LocalDate.of(2026, 11, 27), 20)).thenReturn(List.of(LocalTime.of(9, 0)));
        when(agendaService.disponibilidade(91L, YearMonth.of(2026, 11), 20))
                .thenReturn(List.of(new DiaDisponibilidadeResponse(LocalDate.of(2026, 11, 2), true)));

        mockMvc.perform(get(ENDPOINT + "/horarios").param("data", "2026-11-27").param("dentistaId", "91")
                        .with(comRole("7", "PACIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("09:00"));
        mockMvc.perform(get(ENDPOINT + "/disponibilidade").param("mes", "2026-11").param("dentistaId", "91")
                        .with(comRole("7", "PACIENTE")))
                .andExpect(jsonPath("$[0].temHorarios").value(true));
    }

    @Test
    void deveRetornar400ComErroNoCampoQuandoODentistaNaoEhDoConsultorio() throws Exception {
        when(consultaService.dentistaDaAgenda(7L, 555L))
                .thenThrow(new CamposInvalidosException("dentistaId", "Escolha um dentista do seu consultório."));

        mockMvc.perform(get(ENDPOINT + "/horarios").param("data", "2026-11-27").param("dentistaId", "555")
                        .with(comRole("7", "PACIENTE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.dentistaId").exists());
    }

    @Test
    void listaDentistasSoParaPaciente() throws Exception {
        when(consultaService.dentistasDoConsultorio(7L))
                .thenReturn(List.of(new com.sistema.odontologico.consulta.dtos.DentistaResponse(90L, "Dra. Ana")));

        mockMvc.perform(get(ENDPOINT + "/dentistas")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ENDPOINT + "/dentistas").with(comRole("9", "DENTISTA"))).andExpect(status().isForbidden());
        mockMvc.perform(get(ENDPOINT + "/dentistas").with(comRole("7", "PACIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(90))
                .andExpect(jsonPath("$[0].nome").value("Dra. Ana"))
                .andExpect(jsonPath("$[0].email").doesNotExist());
    }

    @Test
    void deveRetornar400ParaHorarioInvalido() throws Exception {
        when(consultaService.criar(eq(7L), any(ConsultaRequest.class))).thenThrow(new HorarioInvalidoException());

        mockMvc.perform(post(ENDPOINT).with(usuario())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(FUTURO.toString(), "CANAL")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Horário inválido"));
    }
}
