package com.sistema.odontologico.autenticacao;

import com.sistema.odontologico.autenticacao.controller.AuthenticationController;
import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.exception.AuthenticationExceptionHandler;
import com.sistema.odontologico.autenticacao.exception.InvalidCredentialsException;
import com.sistema.odontologico.autenticacao.service.AuthenticationService;
import com.sistema.odontologico.autenticacao.service.LoginAttemptService;
import com.sistema.odontologico.autenticacao.service.Perfil;
import com.sistema.odontologico.autenticacao.service.PerfilService;
import com.sistema.odontologico.autenticacao.service.TokenService;
import com.sistema.odontologico.config.SecurityConfig;
import com.sistema.odontologico.dentista.entity.Dentist;
import com.sistema.odontologico.paciente.entity.Patient;
import com.sistema.odontologico.paciente.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /me mantém o contrato { id, name, email, role }, com o nome vindo do perfil. */
@WebMvcTest(AuthenticationController.class)
@Import({SecurityConfig.class, AuthenticationExceptionHandler.class})
class CurrentUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private TokenService tokenService;

    @MockitoBean
    private LoginAttemptService loginAttemptService;

    @MockitoBean
    private PerfilService perfilService;

    private static Login login(Long id, Role role, String email) {
        Login login = new Login();
        login.setId(id);
        login.setRole(role);
        login.setEmail(email);
        return login;
    }

    private static RequestPostProcessor token(String sub) {
        return SecurityMockMvcRequestPostProcessors.jwt().jwt(jwt -> jwt.subject(sub));
    }

    @Test
    void pacienteVeOProprioNomeESemSenha() throws Exception {
        Patient paciente = new Patient();
        paciente.setNome("Maria Silva");
        when(perfilService.buscar(7L))
                .thenReturn(new Perfil(login(7L, Role.PACIENTE, "maria@email.com"), paciente, null, List.of()));

        mockMvc.perform(get("/api/auth/me").with(token("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.name").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("maria@email.com"))
                .andExpect(jsonPath("$.role").value("PACIENTE"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void dentistaVeONomeDoPerfilDeDentista() throws Exception {
        Dentist dentista = new Dentist();
        dentista.setNome("Dra. Ana");
        when(perfilService.buscar(9L))
                .thenReturn(new Perfil(login(9L, Role.DENTISTA, "ana@email.com"), null, dentista, List.of()));

        mockMvc.perform(get("/api/auth/me").with(token("9")))
                .andExpect(jsonPath("$.name").value("Dra. Ana"))
                .andExpect(jsonPath("$.role").value("DENTISTA"));
    }

    @Test
    void adminSemPerfilUsaOEmailComoNome() throws Exception {
        when(perfilService.buscar(1L))
                .thenReturn(new Perfil(login(1L, Role.ADMIN, "admin@email.com"), null, null, List.of()));

        mockMvc.perform(get("/api/auth/me").with(token("1")))
                .andExpect(jsonPath("$.name").value("admin@email.com"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void tokenDeLoginRemovidoRecebe401() throws Exception {
        when(perfilService.buscar(7L)).thenThrow(new InvalidCredentialsException());

        mockMvc.perform(get("/api/auth/me").with(token("7"))).andExpect(status().isUnauthorized());
    }
}
