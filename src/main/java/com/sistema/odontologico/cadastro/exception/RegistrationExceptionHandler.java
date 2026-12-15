package com.sistema.odontologico.cadastro.exception;

import com.sistema.odontologico.cadastro.controller.RegistrationController;
import com.sistema.odontologico.config.CamposInvalidosException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Traduz as exceções do cadastro em respostas HTTP no formato
 * Problem Details (RFC 9457). Restrito ao controller de cadastro
 * para não interferir nas demais funcionalidades.
 */
@RestControllerAdvice(assignableTypes = RegistrationController.class)
public class RegistrationExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Os dados informados são inválidos.");
        problem.setTitle("Dados inválidos");
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "O corpo da requisição está ausente ou malformado.");
        problem.setTitle("Requisição inválida");
        return problem;
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ProblemDetail handleEmailAlreadyRegistered(EmailAlreadyRegisteredException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("E-mail já cadastrado");
        problem.setProperty("errors", Map.of("email", "E-mail já cadastrado."));
        return problem;
    }

    @ExceptionHandler(ConsultorioAlreadyExistsException.class)
    public ProblemDetail handleConsultorioAlreadyExists(ConsultorioAlreadyExistsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Consultório já cadastrado");
        problem.setProperty("errors", Map.of("nomeConsultorio", ex.getMessage()));
        return problem;
    }

    /** Validação que depende do tipo de cadastro e do banco (feita no serviço). */
    @ExceptionHandler(CamposInvalidosException.class)
    public ProblemDetail handleCamposInvalidos(CamposInvalidosException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Os dados informados são inválidos.");
        problem.setTitle("Dados inválidos");
        problem.setProperty("errors", ex.getErrors());
        return problem;
    }
}
