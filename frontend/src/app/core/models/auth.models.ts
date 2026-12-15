export interface LoginRequest {
  email: string;
  password: string;
}

/** Resposta do login: token Bearer (JWT) e validade em segundos. */
export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
}

export type Role = 'PACIENTE' | 'DENTISTA' | 'ADMIN';

/** Tipos de conta aceitos no cadastro público (ADMIN nunca). */
export type TipoUsuario = 'PACIENTE' | 'DENTISTA';

export interface CurrentUser {
  id: number;
  name: string;
  email: string;
  role: Role;
}

/**
 * DENTISTA informa `cidade` e `nomeConsultorio` (cria o consultório); PACIENTE informa `consultorioId`.
 * O servidor ignora os campos que não pertencem ao tipo.
 */
export interface RegistrationRequest {
  name: string;
  email: string;
  password: string;
  tipoUsuario: TipoUsuario;
  cidade?: string;
  nomeConsultorio?: string;
  consultorioId?: number;
  /** Link de convite (só dentista): entra no consultório do convite em vez de criar um. */
  conviteToken?: string;
}

/** O que o link de convite mostra antes do cadastro. */
export interface ConviteInfo {
  nomeConsultorio: string;
  cidade: string;
}

/** Consultório como a busca pública o expõe: só id, nome e cidade. */
export interface ConsultorioResumo {
  id: number;
  nome: string;
  cidade: string;
}

/** GET /api/consultorios: uma página; `temMais` indica se há outra depois dela. */
export interface ConsultoriosPagina {
  itens: ConsultorioResumo[];
  temMais: boolean;
}

export interface BuscaConsultorios {
  cidade: string;
  busca?: string;
  pagina?: number;
  tamanho?: number;
}

export interface RegistrationResponse {
  id: number;
  name: string;
  email: string;
}

/** Corpo de erro (RFC 9457 Problem Details) devolvido pelo cadastro. */
export interface ProblemDetails {
  title?: string;
  detail?: string;
  status?: number;
  errors?: Record<string, string>;
}
