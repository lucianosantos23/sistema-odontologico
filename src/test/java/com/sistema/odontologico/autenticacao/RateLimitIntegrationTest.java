package com.sistema.odontologico.autenticacao;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "app.security.rate-limit.login-max-failures-per-email=3",
        "app.security.rate-limit.login-max-failures-per-ip=1000"
})
class RateLimitIntegrationTest {

    private static final String SENHA = "senhaSegura123";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveBloquearLoginAposFalhasRepetidasDoMesmoEmail() throws Exception {
        String email = emailUnico();
        cadastrar(email).andExpect(status().isCreated());

        for (int i = 0; i < 3; i++) {
            login(email, "errada" + i).andExpect(status().isUnauthorized());
        }

        // Mesmo com a senha correta, fica bloqueado durante a janela
        login(email, SENHA)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void bloqueioDeUmEmailNaoAfetaOutros() throws Exception {
        String bloqueado = emailUnico();
        String outro = emailUnico();
        cadastrar(outro).andExpect(status().isCreated());

        for (int i = 0; i < 3; i++) {
            login(bloqueado, "errada").andExpect(status().isUnauthorized());
        }
        login(bloqueado, "errada").andExpect(status().isTooManyRequests());
        login(outro, SENHA).andExpect(status().isOk());
    }

    @Test
    void sucessoZeraOContadorDeFalhas() throws Exception {
        String email = emailUnico();
        cadastrar(email).andExpect(status().isCreated());

        for (int rodada = 0; rodada < 3; rodada++) {
            login(email, "errada").andExpect(status().isUnauthorized());
            login(email, "errada").andExpect(status().isUnauthorized());
            login(email, SENHA).andExpect(status().isOk());
        }
    }

    private ResultActions cadastrar(String email) throws Exception {
        return mockMvc.perform(post("/api/cadastro")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Paciente Teste","email":"%s","password":"%s","tipoUsuario":"DENTISTA",
                         "cidade":"Pouso Alegre","nomeConsultorio":"RL %s"}
                        """.formatted(email, SENHA, UUID.randomUUID())));
    }

    private ResultActions login(String email, String senha) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, senha)));
    }

    private static String emailUnico() {
        return "rl-" + UUID.randomUUID() + "@email.com";
    }
}
