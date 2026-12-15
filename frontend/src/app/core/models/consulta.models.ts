/** Código de um procedimento do catálogo (procedimentos.yml), ex.: AVALIACAO, CANAL. */
export type TipoConsulta = string;

/** Procedimento do catálogo (GET /api/procedimentos): o dentista recebe todos, o paciente só a avaliação. */
export interface Procedimento {
  codigo: TipoConsulta;
  nome: string;
  minutos: number;
}

export interface Consulta {
  id: number;
  /** Data/hora local sem fuso, ex.: 2026-11-03T14:30:00. */
  dataHora: string;
  tipo: TipoConsulta;
  duracaoMinutos: number;
  observacoes: string | null;
  /** Dentista com quem a consulta foi marcada. */
  dentistaNome?: string;
}

/** Dentista do consultório do paciente (GET /api/consultas/dentistas). */
export interface Dentista {
  id: number;
  nome: string;
}

/** Disponibilidade de um dia do mês (GET /api/consultas/disponibilidade). */
export interface DiaDisponibilidade {
  /** yyyy-MM-dd */
  data: string;
  temHorarios: boolean;
}

/**
 * Um início da agenda do dentista. Ocupado: os campos da consulta e `duracaoMinutos`. Livre: `minutosLivres`
 * (contíguos dali em diante) e `agendavel`.
 */
export interface AgendaItem {
  /** HH:mm */
  hora: string;
  consultaId?: number;
  nomePaciente?: string;
  tipo?: TipoConsulta;
  observacoes?: string;
  duracaoMinutos?: number;
  minutosLivres?: number;
  /** Só nos livres: respeita a antecedência mínima e cabe ao menos o menor procedimento. */
  agendavel?: boolean;
}

/** Janela contínua de trabalho do dia (HH:mm), já sem o almoço. */
export interface PeriodoAgenda {
  inicio: string;
  fim: string;
}

/** GET /api/consultas/agenda: todos os horários do dia, livres e ocupados. */
export interface AgendaDia {
  /** yyyy-MM-dd */
  data: string;
  /** Só na resposta do dia (`/agenda`); na semana vem em `AgendaSemana`. */
  passoMinutos?: number;
  /** Dia sem expediente ou feriado. */
  fechado: boolean;
  periodos: PeriodoAgenda[];
  itens: AgendaItem[];
}

/** GET /api/consultas/agenda/semana: segunda a sexta da semana que contém a data pedida. */
export interface AgendaSemana {
  /** Segunda-feira, yyyy-MM-dd */
  inicio: string;
  /** Sexta-feira, yyyy-MM-dd */
  fim: string;
  /** Granularidade da grade (minutos entre dois inícios). */
  passoMinutos: number;
  dias: AgendaDia[];
}

/** Quem é o dono da agenda e o paciente com conta não são enviados: o backend deriva do token. */
export interface ConsultaRequest {
  dataHora: string;
  tipo: TipoConsulta;
  observacoes?: string;
  /** Só o dentista informa: o paciente com conta agenda para si mesmo. */
  nomePaciente?: string;
  /** Só o paciente envia: o dentista escolhido, entre os do seu consultório. */
  dentistaId?: number;
}
