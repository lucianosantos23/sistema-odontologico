export type StatusConvite = 'ATIVO' | 'USADO' | 'EXPIRADO';

/** Resposta de POST /api/convites: o token só aparece nesta resposta. */
export interface ConviteCriado {
  id: number;
  token: string;
  /** Instante ISO (UTC). */
  expiraEm: string;
}

export interface ConviteResumo {
  id: number;
  criadoEm: string;
  expiraEm: string;
  status: StatusConvite;
  criadoPor: string;
}
