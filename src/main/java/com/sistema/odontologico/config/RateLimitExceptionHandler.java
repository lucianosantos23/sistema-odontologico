package com.sistema.odontologico.config;

import com.sistema.odontologico.autenticacao.controller.AuthenticationController;
import com.sistema.odontologico.cadastro.controller.RegistrationController;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Responde 429 com o cabeçalho Retry-After quando o limite de tentativas é excedido. */
@RestControllerAdvice(assignableTypes = {AuthenticationController.class, RegistrationController.class})
public class RateLimitExceptionHandler {

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ProblemDetail> handleTooManyRequests(TooManyRequestsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problem.setTitle("Muitas tentativas");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(problem);
    }
}
