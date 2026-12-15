package com.sistema.odontologico.consulta.repository;

import com.sistema.odontologico.consulta.entity.Consulta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ConsultaRepository extends JpaRepository<Consulta, Long> {

    List<Consulta> findByPacienteIdOrderByDataHoraAsc(Long pacienteId);

    /** Início e duração das consultas no intervalo (para calcular disponibilidade sem carregar entidades). */
    @Query("select new com.sistema.odontologico.consulta.repository.Ocupacao(c.dataHora, c.duracaoMinutos) "
            + "from Consulta c where c.dentista.id = :dentistaId and c.dataHora >= :inicio and c.dataHora < :fim")
    List<Ocupacao> findOcupacoesBetween(
            @Param("dentistaId") Long dentistaId,
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim);

    /** Consultas da agenda de um dentista no intervalo, em ordem de horário (uma única query). */
    @Query("select c from Consulta c where c.dentista.id = :dentistaId and c.dataHora >= :inicio and c.dataHora < :fim order by c.dataHora")
    List<Consulta> findDaAgendaBetween(
            @Param("dentistaId") Long dentistaId,
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim);
}
