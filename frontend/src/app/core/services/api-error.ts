import { HttpErrorResponse } from '@angular/common/http';
import { ProblemDetails } from '../models/auth.models';

export interface ApiErrorInfo {
  message: string;
  fieldErrors: Record<string, string>;
}

const NETWORK_ERROR = 'Não foi possível conectar ao servidor. Verifique sua conexão e tente novamente.';
const TOO_MANY_ERROR = 'Muitas tentativas. Aguarde alguns minutos e tente novamente.';
const GENERIC_ERROR = 'Ocorreu um erro inesperado. Tente novamente mais tarde.';

/** Converte erros HTTP em mensagens seguras para exibição (sem detalhes internos). */
export function parseLoginError(err: unknown): string {
  if (!(err instanceof HttpErrorResponse)) return GENERIC_ERROR;
  if (err.status === 0) return NETWORK_ERROR;
  if (err.status === 401) return 'E-mail ou senha inválidos.';
  if (err.status === 429) return TOO_MANY_ERROR;
  if (err.status === 400) return 'Verifique os dados informados e tente novamente.';
  return GENERIC_ERROR;
}

/** Erros das consultas: mostra o `detail` do ProblemDetails (mensagens do backend são seguras). */
export function parseConsultaError(err: unknown): ApiErrorInfo {
  const empty: Record<string, string> = {};
  if (!(err instanceof HttpErrorResponse)) return { message: GENERIC_ERROR, fieldErrors: empty };
  if (err.status === 0) return { message: NETWORK_ERROR, fieldErrors: empty };
  if (err.status === 429) return { message: TOO_MANY_ERROR, fieldErrors: empty };

  const body = (typeof err.error === 'object' && err.error !== null ? err.error : {}) as ProblemDetails;
  if ([400, 403, 404, 409].includes(err.status)) {
    return {
      message: body.detail ?? 'Não foi possível concluir a operação.',
      fieldErrors: body.errors ?? empty,
    };
  }
  return { message: GENERIC_ERROR, fieldErrors: empty };
}

export function parseRegistrationError(err: unknown): ApiErrorInfo {
  const empty: Record<string, string> = {};
  if (!(err instanceof HttpErrorResponse)) return { message: GENERIC_ERROR, fieldErrors: empty };
  if (err.status === 0) return { message: NETWORK_ERROR, fieldErrors: empty };

  const body = (typeof err.error === 'object' && err.error !== null ? err.error : {}) as ProblemDetails;
  if (err.status === 409) {
    // Consultório repetido na cidade (erro no campo) ou e-mail já usado
    if (body.errors?.['nomeConsultorio']) {
      return { message: 'Já existe um consultório com este nome nesta cidade.', fieldErrors: body.errors };
    }
    return { message: 'Já existe um cadastro com este e-mail.', fieldErrors: { email: 'E-mail já cadastrado.' } };
  }
  if (err.status === 429) return { message: TOO_MANY_ERROR, fieldErrors: empty };
  if (err.status === 400) {
    return {
      message: 'Corrija os campos destacados e tente novamente.',
      fieldErrors: body.errors ?? empty,
    };
  }
  return { message: GENERIC_ERROR, fieldErrors: empty };
}
