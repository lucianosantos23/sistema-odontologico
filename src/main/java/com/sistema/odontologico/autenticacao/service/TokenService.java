package com.sistema.odontologico.autenticacao.service;

import com.sistema.odontologico.autenticacao.dtos.AuthenticationResponse;
import com.sistema.odontologico.config.JwtProperties;
import com.sistema.odontologico.config.SecurityConfig;
import com.sistema.odontologico.autenticacao.entity.Login;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final JwtProperties properties;

    public TokenService(JwtEncoder encoder, JwtProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    public AuthenticationResponse gerar(Login login) {
        Instant agora = Instant.now();
        Instant expiraEm = agora.plus(properties.expiration());

        // sub = id do login. Apenas o necessário para autorizar: sem nome, e-mail ou qualquer dado sensível
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(String.valueOf(login.getId()))
                .id(UUID.randomUUID().toString())
                .issuedAt(agora)
                .expiresAt(expiraEm)
                .claim(SecurityConfig.ROLES_CLAIM, List.of(login.getRole().name()))
                .build();

        String token = encoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        return AuthenticationResponse.bearer(token, properties.expiration().toSeconds());
    }
}
