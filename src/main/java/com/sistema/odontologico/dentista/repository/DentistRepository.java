package com.sistema.odontologico.dentista.repository;

import com.sistema.odontologico.dentista.entity.Dentist;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DentistRepository extends JpaRepository<Dentist, Long> {

    Optional<Dentist> findByLoginId(Long loginId);

    /** Os dentistas que o paciente pode escolher: os do consultório dele, por nome. */
    List<Dentist> findByConsultorioIdOrderByNomeAscIdAsc(Long consultorioId);

    /** Trava a linha do dentista até o fim da transação: serializa os agendamentos da mesma agenda. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Dentist d where d.id = :id")
    Optional<Dentist> findByIdForUpdate(@Param("id") Long id);
}
