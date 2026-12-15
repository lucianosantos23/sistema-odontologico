package com.sistema.odontologico.autenticacao.repository;

import com.sistema.odontologico.autenticacao.entity.Login;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AuthenticationRepository
        extends JpaRepository<Login, Long> {

    Optional<Login> findByEmail(String email);

    boolean existsByEmail(String email);
}
