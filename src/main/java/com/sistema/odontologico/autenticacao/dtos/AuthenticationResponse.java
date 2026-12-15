package com.sistema.odontologico.autenticacao.dtos;

public record AuthenticationResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {

    public static AuthenticationResponse bearer(String accessToken, long expiresInSeconds) {
        return new AuthenticationResponse(accessToken, "Bearer", expiresInSeconds);
    }
}
