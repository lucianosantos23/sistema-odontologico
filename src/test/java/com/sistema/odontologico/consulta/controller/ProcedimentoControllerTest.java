package com.sistema.odontologico.consulta.controller;

import com.sistema.odontologico.config.SecurityConfig;
import com.sistema.odontologico.consulta.dtos.ProcedimentoResponse;
import com.sistema.odontologico.consulta.service.ConsultaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProcedimentoController.class)
@Import(SecurityConfig.class)
class ProcedimentoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsultaService consultaService;

    @Test
    void exigeAutenticacao() throws Exception {
        mockMvc.perform(get("/api/procedimentos")).andExpect(status().isUnauthorized());
    }

    @Test
    void devolveOQueOServicoPermiteAoUsuarioDoToken() throws Exception {
        when(consultaService.procedimentosDisponiveis(9L)).thenReturn(List.of(
                new ProcedimentoResponse("AVALIACAO", "Avaliação", 20),
                new ProcedimentoResponse("CANAL", "Canal", 40)));
        when(consultaService.procedimentosDisponiveis(7L)).thenReturn(List.of(
                new ProcedimentoResponse("AVALIACAO", "Avaliação", 20)));

        mockMvc.perform(get("/api/procedimentos").with(SecurityMockMvcRequestPostProcessors.jwt().jwt(j -> j.subject("9"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].codigo").value("CANAL"))
                .andExpect(jsonPath("$[1].nome").value("Canal"))
                .andExpect(jsonPath("$[1].minutos").value(40));
        mockMvc.perform(get("/api/procedimentos").with(SecurityMockMvcRequestPostProcessors.jwt().jwt(j -> j.subject("7"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigo").value("AVALIACAO"));
    }
}
