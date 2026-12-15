package com.sistema.odontologico.consultorio.repository;

import com.sistema.odontologico.consultorio.entity.Consultorio;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultorioRepository extends JpaRepository<Consultorio, Long> {

    boolean existsByCidadeAndChaveNome(String cidade, String chaveNome);

    Slice<Consultorio> findByCidade(String cidade, Pageable pageable);

    // O Spring Data escapa %, _ e \ do termo antes de montar o LIKE
    Slice<Consultorio> findByCidadeAndNomeContainingIgnoreCase(String cidade, String busca, Pageable pageable);
}
