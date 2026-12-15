package com.sistema.odontologico.cadastro.controller;

import com.sistema.odontologico.cadastro.dtos.RegistrationRequest;
import com.sistema.odontologico.cadastro.dtos.RegistrationResponse;
import com.sistema.odontologico.cadastro.exception.ConsultorioAlreadyExistsException;
import com.sistema.odontologico.cadastro.exception.EmailAlreadyRegisteredException;
import com.sistema.odontologico.cadastro.exception.RegistrationExceptionHandler;
import com.sistema.odontologico.cadastro.service.RegistrationRateLimiter;
import com.sistema.odontologico.cadastro.service.RegistrationService;
import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RegistrationController.class)
@Import({SecurityConfig.class, RegistrationExceptionHandler.class})
class RegistrationControllerTest {

    private static final String ENDPOINT = "/api/cadastro";
    private static final String PACIENTE = """
            {"name":"Maria Silva","email":"maria@email.com","password":"senhaSegura123","tipoUsuario":"PACIENTE","consultorioId":3}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegistrationService registrationService;

    @MockitoBean
    private RegistrationRateLimiter rateLimiter;

    @Test
    void deveRetornar201SemExporSenha() throws Exception {
        when(registrationService.cadastrar(any(RegistrationRequest.class)))
                .thenReturn(new RegistrationResponse(1L, "Maria Silva", "maria@email.com"));

        mockMvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content(PACIENTE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("maria@email.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void deveRetornar400ParaCamposAusentesOuInvalidos() throws Exception {
        mockMvc.perform(post(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","email":"email-invalido","password":"123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").value("O e-mail informado é inválido."))
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.tipoUsuario").exists());

        verify(registrationService, never()).cadastrar(any());
    }

    @Test
    void deveRetornar400ParaTipoAdminOuDesconhecido() throws Exception {
        mockMvc.perform(post(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"X","email":"x@email.com","password":"senhaSegura123","tipoUsuario":"ADMIN"}
                                """))
                .andExpect(status().isBadRequest());

        verify(registrationService, never()).cadastrar(any());
    }

    @Test
    void deveRetornar400ParaCorpoAusente() throws Exception {
        mockMvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400ComErrosPorCampoDaValidacaoDoServico() throws Exception {
        when(registrationService.cadastrar(any(RegistrationRequest.class)))
                .thenThrow(new CamposInvalidosException("consultorioId", "Selecione o consultório."));

        mockMvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content(PACIENTE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.consultorioId").value("Selecione o consultório."));
    }

    @Test
    void deveRetornar409ParaEmailJaCadastrado() throws Exception {
        when(registrationService.cadastrar(any(RegistrationRequest.class)))
                .thenThrow(new EmailAlreadyRegisteredException("maria@email.com"));

        mockMvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content(PACIENTE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("E-mail já cadastrado"))
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void deveRetornar409ComErroNoCampoParaConsultorioDuplicado() throws Exception {
        when(registrationService.cadastrar(any(RegistrationRequest.class)))
                .thenThrow(new ConsultorioAlreadyExistsException());

        mockMvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Ana","email":"ana@email.com","password":"senhaSegura123","tipoUsuario":"DENTISTA",
                         "cidade":"Pouso Alegre","nomeConsultorio":"Sorriso"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.nomeConsultorio").exists());
    }
}
