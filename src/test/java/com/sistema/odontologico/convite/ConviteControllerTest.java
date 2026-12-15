package com.sistema.odontologico.convite;

import com.sistema.odontologico.config.SecurityConfig;
import com.sistema.odontologico.convite.controller.ConviteController;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteCriadoResponse;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteInfoResponse;
import com.sistema.odontologico.convite.dtos.ConviteDtos.ConviteResumoResponse;
import com.sistema.odontologico.convite.entity.Convite;
import com.sistema.odontologico.convite.exception.ConviteExceptionHandler;
import com.sistema.odontologico.convite.exception.ConviteInvalidoException;
import com.sistema.odontologico.convite.service.ConviteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConviteController.class)
@Import({SecurityConfig.class, ConviteExceptionHandler.class})
class ConviteControllerTest {

    private static final Instant EXPIRA = Instant.parse("2026-11-08T12:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConviteService service;

    private static RequestPostProcessor como(String sub, String role) {
        return SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(jwt -> jwt.subject(sub))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void dentistaGeraOLinkQueAparecePelaUnicaVezSemCache() throws Exception {
        when(service.criar(9L)).thenReturn(new ConviteCriadoResponse(1L, "token-abc", EXPIRA));

        mockMvc.perform(post("/api/convites").with(como("9", "DENTISTA")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.token").value("token-abc"))
                .andExpect(jsonPath("$.expiraEm").exists());
    }

    @Test
    void gerenciarConvitesExigeDentista() throws Exception {
        mockMvc.perform(post("/api/convites")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/convites")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/convites").with(como("7", "PACIENTE"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/convites").with(como("7", "PACIENTE"))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/convites/1").with(como("7", "PACIENTE"))).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void listaOsConvitesSemExporToken() throws Exception {
        when(service.listar(9L)).thenReturn(List.of(
                new ConviteResumoResponse(1L, EXPIRA.minusSeconds(100), EXPIRA, Convite.Status.ATIVO, "Dra. Ana")));

        mockMvc.perform(get("/api/convites").with(como("9", "DENTISTA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ATIVO"))
                .andExpect(jsonPath("$[0].criadoPor").value("Dra. Ana"))
                .andExpect(jsonPath("$[0].token").doesNotExist())
                .andExpect(jsonPath("$[0].tokenHash").doesNotExist());
    }

    @Test
    void excluiEResponde404ParaConviteDeOutroConsultorio() throws Exception {
        mockMvc.perform(delete("/api/convites/1").with(como("9", "DENTISTA"))).andExpect(status().isNoContent());
        verify(service).excluir(9L, 1L);

        doThrow(new ConviteInvalidoException()).when(service).excluir(9L, 2L);
        mockMvc.perform(delete("/api/convites/2").with(como("9", "DENTISTA"))).andExpect(status().isNotFound());
    }

    @Test
    void consultaDoLinkEPublicaEMostraSoNomeECidade() throws Exception {
        when(service.consultar("token-abc")).thenReturn(new ConviteInfoResponse("Sorriso", "Pouso Alegre"));

        mockMvc.perform(get("/api/convites/publico/token-abc"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.nomeConsultorio").value("Sorriso"))
                .andExpect(jsonPath("$.cidade").value("Pouso Alegre"))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void linkInvalidoOuVencidoRetornaSempre404Generico() throws Exception {
        when(service.consultar("ruim")).thenThrow(new ConviteInvalidoException());

        mockMvc.perform(get("/api/convites/publico/ruim"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Convite inválido ou expirado."));
    }
}
