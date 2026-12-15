package com.sistema.odontologico.consultorio;

import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consultorio.config.CidadesProperties;
import com.sistema.odontologico.consultorio.dtos.ConsultoriosPaginaResponse;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.consultorio.repository.ConsultorioRepository;
import com.sistema.odontologico.consultorio.service.ConsultorioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ConsultorioServiceTest {

    private ConsultorioRepository repository;
    private ConsultorioService service;

    @BeforeEach
    void setUp() {
        repository = mock(ConsultorioRepository.class);
        CidadesProperties cidades = new CidadesProperties();
        cidades.setCidades(List.of("Pouso Alegre", " Outra Cidade "));
        service = new ConsultorioService(repository, cidades);
    }

    private static Consultorio consultorio(long id, String nome) {
        Consultorio c = new Consultorio();
        c.setId(id);
        c.setNome(nome);
        c.setCidade("Pouso Alegre");
        return c;
    }

    private Pageable paginaUsada(String busca) {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        if (busca == null) {
            verify(repository).findByCidade(eq("Pouso Alegre"), captor.capture());
        } else {
            verify(repository).findByCidadeAndNomeContainingIgnoreCase(eq("Pouso Alegre"), eq(busca), captor.capture());
        }
        return captor.getValue();
    }

    @Test
    void listaAsCidadesConfiguradasSemEspacosSobrando() {
        assertThat(service.listarCidades()).containsExactly("Pouso Alegre", "Outra Cidade");
    }

    @Test
    void cidadeAusenteOuForaDaListaEhRejeitadaSemConsultarOBanco() {
        for (String cidade : new String[]{null, "", "Nenhuma"}) {
            assertThatThrownBy(() -> service.buscar(cidade, null, 0, null))
                    .isInstanceOfSatisfying(CamposInvalidosException.class,
                            ex -> assertThat(ex.getErrors()).containsKey("cidade"));
        }
        verifyNoInteractions(repository);
    }

    @Test
    void paginaNegativaOuTamanhoMenorQueUmSaoRejeitados() {
        assertThatThrownBy(() -> service.buscar("Pouso Alegre", null, -1, null))
                .isInstanceOfSatisfying(CamposInvalidosException.class, ex -> assertThat(ex.getErrors()).containsKey("pagina"));
        assertThatThrownBy(() -> service.buscar("Pouso Alegre", null, 0, 0))
                .isInstanceOfSatisfying(CamposInvalidosException.class, ex -> assertThat(ex.getErrors()).containsKey("tamanho"));
    }

    @Test
    void tamanhoPadraoEhVinteEMaximoEhCinquenta() {
        when(repository.findByCidade(any(), any())).thenReturn(new SliceImpl<>(List.of()));

        service.buscar("pouso alegre", null, 0, null);
        service.buscar("Pouso Alegre", "  ", 2, 500);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository, org.mockito.Mockito.times(2)).findByCidade(eq("Pouso Alegre"), captor.capture());
        assertThat(captor.getAllValues().get(0).getPageSize()).isEqualTo(20);
        assertThat(captor.getAllValues().get(1).getPageSize()).isEqualTo(50);
        assertThat(captor.getAllValues().get(1).getPageNumber()).isEqualTo(2);
    }

    @Test
    void buscaFiltraPorNomeOrdenaPorNomeEIndicaSeTemMais() {
        Pageable pagina = org.springframework.data.domain.PageRequest.of(0, 2);
        when(repository.findByCidadeAndNomeContainingIgnoreCase(eq("Pouso Alegre"), eq("sorr"), any()))
                .thenReturn(new SliceImpl<>(List.of(consultorio(1, "Sorriso A"), consultorio(2, "Sorriso B")), pagina, true));

        ConsultoriosPaginaResponse resposta = service.buscar("Pouso Alegre", "  sorr ", 0, 2);

        assertThat(resposta.temMais()).isTrue();
        assertThat(resposta.itens()).extracting("nome").containsExactly("Sorriso A", "Sorriso B");
        assertThat(resposta.itens().get(0).cidade()).isEqualTo("Pouso Alegre");
        assertThat(paginaUsada("sorr").getSort().toString()).contains("nome: ASC");
    }
}
