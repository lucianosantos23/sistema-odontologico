package com.sistema.odontologico.consultorio.service;

import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consultorio.config.CidadesProperties;
import com.sistema.odontologico.consultorio.dtos.ConsultorioResponse;
import com.sistema.odontologico.consultorio.dtos.ConsultoriosPaginaResponse;
import com.sistema.odontologico.consultorio.entity.Consultorio;
import com.sistema.odontologico.consultorio.repository.ConsultorioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Busca pública de consultórios (usada no cadastro de paciente, antes do login). */
@Service
public class ConsultorioService {

    public static final int TAMANHO_PADRAO = 20;
    public static final int TAMANHO_MAXIMO = 50;

    private final ConsultorioRepository repository;
    private final CidadesProperties cidades;

    public ConsultorioService(ConsultorioRepository repository, CidadesProperties cidades) {
        this.repository = repository;
        this.cidades = cidades;
    }

    public List<String> listarCidades() {
        return List.copyOf(cidades.getCidades());
    }

    @Transactional(readOnly = true)
    public ConsultoriosPaginaResponse buscar(String cidade, String busca, int pagina, Integer tamanho) {
        Map<String, String> erros = new LinkedHashMap<>();
        String cidadeOficial = cidades.canonica(cidade).orElse(null);
        if (cidadeOficial == null) {
            erros.put("cidade", "Informe uma cidade válida.");
        }
        if (pagina < 0) {
            erros.put("pagina", "A página não pode ser negativa.");
        }
        if (tamanho != null && tamanho < 1) {
            erros.put("tamanho", "O tamanho deve ser de pelo menos 1.");
        }
        if (!erros.isEmpty()) {
            throw new CamposInvalidosException(erros);
        }

        // Tamanho acima do limite é reduzido: a busca pública nunca devolve mais que o máximo
        int limite = tamanho == null ? TAMANHO_PADRAO : Math.min(tamanho, TAMANHO_MAXIMO);
        PageRequest pageable = PageRequest.of(pagina, limite, Sort.by("nome").ascending().and(Sort.by("id")));

        String termo = busca == null ? "" : busca.trim();
        Slice<Consultorio> resultado = termo.isEmpty()
                ? repository.findByCidade(cidadeOficial, pageable)
                : repository.findByCidadeAndNomeContainingIgnoreCase(cidadeOficial, termo, pageable);

        return new ConsultoriosPaginaResponse(
                resultado.getContent().stream().map(ConsultorioResponse::from).toList(),
                resultado.hasNext());
    }
}
