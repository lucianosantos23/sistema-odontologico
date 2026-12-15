/**
 * Configuração centralizada do frontend.
 *
 * - API_BASE_URL: vazio = mesma origem; em desenvolvimento o `proxy.conf.json`
 *   encaminha /api para o backend (sem necessidade de CORS). Em produção, defina
 *   a URL absoluta do backend (ex.: 'https://api.exemplo.com') caso ele esteja em outra origem.
 */
export const API_BASE_URL = '';

export const API_ENDPOINTS = {
  login: '/api/auth/login',
  cadastro: '/api/cadastro',
  me: '/api/auth/me',
  cidades: '/api/cidades',
  consultorios: '/api/consultorios',
  convites: '/api/convites',
  /** Consulta pública do link de convite: `${convitePublico}/<token>`. */
  convitePublico: '/api/convites/publico',
  dentistas: '/api/consultas/dentistas',
  consultas: '/api/consultas',
  disponibilidade: '/api/consultas/disponibilidade',
  horarios: '/api/consultas/horarios',
  agenda: '/api/consultas/agenda',
  agendaSemana: '/api/consultas/agenda/semana',
  procedimentos: '/api/procedimentos',
} as const;

/** Caminhos das páginas Angular (independentes dos endpoints da API). */
export const APP_ROUTES = {
  login: 'login',
  cadastro: 'cadastro',
  /** Cadastro por link de convite: `convite/:token`. */
  convite: 'convite',
  /** Convites de dentista (área do dentista). */
  convites: 'convites',
  /** Destino após o login (rota protegida por authGuard). */
  afterLogin: 'inicio',
  consultas: 'consultas',
  novaConsulta: 'consultas/nova',
  /** Agenda do dia, exclusiva do dentista. */
  agenda: 'agenda',
} as const;
