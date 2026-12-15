package com.sistema.odontologico.convite.repository;

import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.convite.entity.Convite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ConviteRepository extends JpaRepository<Convite, Long> {

    @Query("select c from Convite c join fetch c.consultorio where c.tokenHash = :hash")
    Optional<Convite> findByTokenHash(@Param("hash") String hash);

    @Query("select c from Convite c join fetch c.criadoPor where c.consultorio.id = :consultorioId order by c.criadoEm desc")
    List<Convite> findDoConsultorio(@Param("consultorioId") Long consultorioId);

    Optional<Convite> findByIdAndConsultorioId(Long id, Long consultorioId);

    /**
     * Marca o convite como usado de forma atômica: só uma requisição vence quando duas tentam usar o mesmo
     * link ao mesmo tempo (devolve 0 para as demais, para convites já usados, excluídos ou vencidos).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Convite c set c.usadoEm = :agora, c.usadoPor = :login "
            + "where c.id = :id and c.usadoEm is null and c.expiraEm > :agora")
    int marcarUsado(@Param("id") Long id, @Param("login") Login login, @Param("agora") Instant agora);
}
