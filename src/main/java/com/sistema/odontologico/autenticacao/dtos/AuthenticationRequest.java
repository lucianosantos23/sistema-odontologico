package com.sistema.odontologico.autenticacao.dtos;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthenticationRequest(
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "O e-mail informado é inválido.")
        @Size(max = 255, message = "O e-mail deve ter no máximo 255 caracteres.")
        String email,

        // Limite evita processar senhas gigantes no BCrypt
        @NotBlank(message = "A senha é obrigatória.")
        @Size(max = 128, message = "A senha deve ter no máximo 128 caracteres.")
        String password
) {}
