package com.sistema.odontologico.cadastro.dtos;

import com.sistema.odontologico.consultorio.entity.Consultorio;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cadastro público. Os campos de consultório dependem do tipo e são validados no serviço:
 * DENTISTA informa {@code conviteToken} (entra em um consultório existente) ou {@code cidade} e
 * {@code nomeConsultorio} (cria o consultório); PACIENTE informa {@code consultorioId}.
 * Os campos que não pertencem ao tipo são ignorados.
 */
public record RegistrationRequest(
        @NotBlank(message = "O nome completo é obrigatório.")
        @Size(max = 150, message = "O nome completo deve ter no máximo 150 caracteres.")
        String name,

        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "O e-mail informado é inválido.")
        @Size(max = 255, message = "O e-mail deve ter no máximo 255 caracteres.")
        String email,

        // BCrypt considera no máximo 72 bytes da senha
        @NotBlank(message = "A senha é obrigatória.")
        @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres.")
        String password,

        @NotNull(message = "Informe o tipo de cadastro.")
        TipoUsuario tipoUsuario,

        @Size(max = 100, message = "A cidade deve ter no máximo 100 caracteres.")
        String cidade,

        @Size(max = Consultorio.NOME_MAX,
                message = "O nome do consultório deve ter no máximo " + Consultorio.NOME_MAX + " caracteres.")
        String nomeConsultorio,

        Long consultorioId,

        // Link de convite de um consultório (só dentista): entra nele em vez de criar um novo
        @Size(max = 100, message = "Convite inválido.")
        String conviteToken
) {}
