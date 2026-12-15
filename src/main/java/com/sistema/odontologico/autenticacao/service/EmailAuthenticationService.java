package com.sistema.odontologico.autenticacao.service;

import com.sistema.odontologico.autenticacao.dtos.AuthenticationRequest;
import com.sistema.odontologico.autenticacao.entity.Login;
import com.sistema.odontologico.autenticacao.repository.AuthenticationRepository;
import com.sistema.odontologico.paciente.entity.EmailNormalizer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class EmailAuthenticationService implements AuthenticationService {

    private final AuthenticationRepository repository;
    private final PasswordEncoder passwordEncoder;

    // Hash descartável: gasta o mesmo tempo de BCrypt quando o e-mail não existe,
    // impedindo descobrir e-mails cadastrados pelo tempo de resposta.
    private final String hashFicticio;

    public EmailAuthenticationService(
            AuthenticationRepository repository,
            PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.hashFicticio = passwordEncoder.encode("senha-ficticia");
    }

    @Override
    public Optional<Login> autenticar(AuthenticationRequest dados) {
        Optional<Login> login = repository.findByEmail(EmailNormalizer.normalizar(dados.email()));

        String hash = login.map(Login::getPassword).orElse(hashFicticio);
        boolean senhaConfere = passwordEncoder.matches(dados.password(), hash);

        // A conta desativada é recusada depois do BCrypt, para não revelar o motivo pelo tempo
        return login.filter(l -> senhaConfere && l.isAtivo());
    }
}
