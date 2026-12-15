package com.sistema.odontologico.consultorio;

import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.config.SecurityConfig;
import com.sistema.odontologico.consultorio.controller.CidadeController;
import com.sistema.odontologico.consultorio.controller.ConsultorioController;
import com.sistema.odontologico.consultorio.dtos.ConsultorioResponse;
import com.sistema.odontologico.consultorio.dtos.ConsultoriosPaginaResponse;
import com.sistema.odontologico.consultorio.exception.ConsultorioExceptionHandler;
import com.sistema.odontologico.consultorio.service.ConsultorioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Os endpoints de cidades e consultórios são públicos (somente GET): o cadastro vem antes do login. */
@WebMvcTest({ConsultorioController.class, CidadeController.class})
@Import({SecurityConfig.class, ConsultorioExceptionHandler.class})
class ConsultorioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsultorioService service;

    @Test
    void listaCidadesSemAutenticacao() throws Exception {
        when(service.listarCidades()).thenReturn(List.of("Pouso Alegre"));

        mockMvc.perform(get("/api/cidades"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("Pouso Alegre"));
    }

    @Test
    void buscaConsultoriosSemAutenticacaoExpondoSoIdNomeECidade() throws Exception {
        when(service.buscar("Pouso Alegre", "sorr", 1, 10)).thenReturn(new ConsultoriosPaginaResponse(
                List.of(new ConsultorioResponse(3L, "Sorriso", "Pouso Alegre")), true));

        mockMvc.perform(get("/api/consultorios")
                        .param("cidade", "Pouso Alegre").param("busca", "sorr")
                        .param("pagina", "1").param("tamanho", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temMais").value(true))
                .andExpect(jsonPath("$.itens[0].id").value(3))
                .andExpect(jsonPath("$.itens[0].nome").value("Sorriso"))
                .andExpect(jsonPath("$.itens[0].cidade").value("Pouso Alegre"))
                .andExpect(jsonPath("$.itens[0].dentista").doesNotExist());
    }

    @Test
    void parametrosInvalidosViramProblemDetailsComErroPorCampo() throws Exception {
        when(service.buscar(null, null, 0, null))
                .thenThrow(new CamposInvalidosException("cidade", "Informe uma cidade válida."));

        mockMvc.perform(get("/api/consultorios"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.cidade").value("Informe uma cidade válida."));
        mockMvc.perform(get("/api/consultorios").param("cidade", "X").param("pagina", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.pagina").exists());
    }

    @Test
    void apenasGetEhPublico() throws Exception {
        mockMvc.perform(post("/api/consultorios")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/cidades")).andExpect(status().isUnauthorized());
    }
}
