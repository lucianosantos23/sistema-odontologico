package com.sistema.odontologico.convite.exception;

import com.sistema.odontologico.autenticacao.exception.InvalidCredentialsException;
import com.sistema.odontologico.convite.controller.ConviteController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Problem Details (RFC 9457) dos convites. */
@RestControllerAdvice(assignableTypes = ConviteController.class)
public class ConviteExceptionHandler {

    @ExceptionHandler(ConviteInvalidoException.class)
    public ProblemDetail handleConviteInvalido(ConviteInvalidoException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Convite inválido");
        return problem;
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleSessaoInvalida(InvalidCredentialsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Não autenticado");
        return problem;
    }
}
