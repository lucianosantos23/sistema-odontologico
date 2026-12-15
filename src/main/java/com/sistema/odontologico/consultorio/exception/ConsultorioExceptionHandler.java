package com.sistema.odontologico.consultorio.exception;

import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consultorio.controller.CidadeController;
import com.sistema.odontologico.consultorio.controller.ConsultorioController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/** Problem Details (RFC 9457) da busca pública de cidades e consultórios. */
@RestControllerAdvice(assignableTypes = {ConsultorioController.class, CidadeController.class})
public class ConsultorioExceptionHandler {

    @ExceptionHandler(CamposInvalidosException.class)
    public ProblemDetail handleCamposInvalidos(CamposInvalidosException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Requisição inválida");
        problem.setProperty("errors", ex.getErrors());
        return problem;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTipoInvalido(MethodArgumentTypeMismatchException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Parâmetro em formato inválido.");
        problem.setTitle("Requisição inválida");
        problem.setProperty("errors", Map.of(ex.getName(), "Valor inválido."));
        return problem;
    }
}
