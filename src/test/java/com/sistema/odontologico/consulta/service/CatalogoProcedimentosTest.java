package com.sistema.odontologico.consulta.service;

import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consulta.CatalogoDeTeste;
import com.sistema.odontologico.consulta.config.AgendaProperties;
import com.sistema.odontologico.consulta.config.ProcedimentosProperties;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogoProcedimentosTest {

    private final AgendaProperties agenda = new AgendaProperties(); // passo 10

    private CatalogoProcedimentos catalogo(Map<String, Integer> minutos) {
        return new CatalogoProcedimentos(CatalogoDeTeste.propriedades(minutos), agenda);
    }

    private Map<String, Integer> validos() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("AVALIACAO", 20);
        m.put("CANAL", 40);
        return m;
    }

    @Test
    void carregaNaOrdemDoArquivoEBuscaPorCodigo() {
        CatalogoProcedimentos catalogo = CatalogoDeTeste.catalogo();

        assertThat(catalogo.todos()).extracting("codigo")
                .containsExactly("AVALIACAO", "CANAL", "LIMPEZA", "EXTRACAO", "OUTROS");
        assertThat(catalogo.buscar("CANAL")).hasValueSatisfying(p -> {
            assertThat(p.nome()).isEqualTo("Canal");
            assertThat(p.minutos()).isEqualTo(40);
        });
        assertThat(catalogo.buscar("NAO_EXISTE")).isEmpty();
        assertThat(catalogo.buscar(null)).isEmpty();
        assertThat(catalogo.duracaoDe("AVALIACAO")).isEqualTo(20);
        assertThat(catalogo.menorDuracao()).isEqualTo(20);
        assertThat(catalogo.maiorDuracao()).isEqualTo(40);
    }

    @Test
    void codigoForaDoCatalogoViraErroNoCampoTipo() {
        assertThatThrownBy(() -> CatalogoDeTeste.catalogo().duracaoDe("XYZ"))
                .isInstanceOfSatisfying(CamposInvalidosException.class,
                        ex -> assertThat(ex.getErrors()).containsEntry("tipo", "Procedimento inválido."));
    }

    @Test
    void aceitaProcedimentosNovosSemMexerEmCodigo() {
        Map<String, Integer> m = validos();
        m.put("CLAREAMENTO_2", 60);

        assertThat(catalogo(m).duracaoDe("CLAREAMENTO_2")).isEqualTo(60);
    }

    @Test
    void catalogoVazioFalha() {
        assertThatThrownBy(() -> new CatalogoProcedimentos(new ProcedimentosProperties(), agenda))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("nenhum procedimento");
    }

    @Test
    void semAvaliacaoFalha() {
        assertThatThrownBy(() -> catalogo(Map.of("CANAL", 40)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("AVALIACAO");
    }

    @Test
    void minutosZeroOuNegativosFalham() {
        for (int minutos : new int[]{0, -10}) {
            Map<String, Integer> m = validos();
            m.put("CANAL", minutos);
            assertThatThrownBy(() -> catalogo(m))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("maiores que zero");
        }
    }

    @Test
    void minutosNaoMultiplosDoPassoFalham() {
        Map<String, Integer> m = validos();
        m.put("CANAL", 45);

        assertThatThrownBy(() -> catalogo(m))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("múltiplos");
    }

    @Test
    void codigoInvalidoFalha() {
        for (String codigo : new String[]{"canal", "CANAL-2", "COM ESPACO", "A".repeat(21)}) {
            Map<String, Integer> m = validos();
            m.put(codigo, 30);
            assertThatThrownBy(() -> catalogo(m))
                    .as(codigo).isInstanceOf(IllegalStateException.class).hasMessageContaining("inválido");
        }
    }

    @Test
    void nomeEmBrancoFalha() {
        ProcedimentosProperties props = CatalogoDeTeste.propriedades(validos());
        props.getProcedimentos().get("CANAL").setNome("  ");

        assertThatThrownBy(() -> new CatalogoProcedimentos(props, agenda))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("nome");
    }
}
