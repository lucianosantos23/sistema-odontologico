package com.sistema.odontologico.consulta.exception;

import com.sistema.odontologico.autenticacao.exception.InvalidCredentialsException;
import com.sistema.odontologico.config.CamposInvalidosException;
import com.sistema.odontologico.consulta.controller.ConsultaController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/** Problem Details (RFC 9457) das consultas, restrito ao {@link ConsultaController}. */
@RestControllerAdvice(assignableTypes = ConsultaController.class)
public class ConsultaExceptionHandler {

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

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ProblemDetail handleParametroInvalido(Exception ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Parâmetro ausente ou em formato inválido (use mes=aaaa-MM ou data=aaaa-MM-dd conforme a rota).");
        problem.setTitle("Requisição inválida");
        return problem;
    }

    @ExceptionHandler(HorarioInvalidoException.class)
    public ProblemDetail handleHorarioInvalido(HorarioInvalidoException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Horário inválido");
        return problem;
    }

    @ExceptionHandler(HorarioIndisponivelException.class)
    public ProblemDetail handleHorarioIndisponivel(HorarioIndisponivelException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Horário indisponível");
        return problem;
    }

    @ExceptionHandler(ConsultaNotFoundException.class)
    public ProblemDetail handleNotFound(ConsultaNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Consulta não encontrada");
        return problem;
    }

    @ExceptionHandler(CamposInvalidosException.class)
    public ProblemDetail handleCamposInvalidos(CamposInvalidosException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Os dados informados são inválidos.");
        problem.setTitle("Dados inválidos");
        problem.setProperty("errors", ex.getErrors());
        return problem;
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleSessaoInvalida(InvalidCredentialsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Não autenticado");
        return problem;
    }

    @ExceptionHandler(ConsultorioNaoSelecionadoException.class)
    public ProblemDetail handleConsultorioNaoSelecionado(ConsultorioNaoSelecionadoException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Consultório não selecionado");
        return problem;
    }

    @ExceptionHandler(AgendaNaoPermitidaException.class)
    public ProblemDetail handleAgendaNaoPermitida(AgendaNaoPermitidaException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setTitle("Acesso negado");
        return problem;
    }

    @ExceptionHandler(TipoConsultaNaoPermitidaException.class)
    public ProblemDetail handleTipoNaoPermitido(TipoConsultaNaoPermitidaException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setTitle("Tipo de consulta não permitido");
        return problem;
    }

    @ExceptionHandler(ConsultaAccessDeniedException.class)
    public ProblemDetail handleAccessDenied(ConsultaAccessDeniedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setTitle("Acesso negado");
        return problem;
    }
}
