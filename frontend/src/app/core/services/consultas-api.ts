import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL, API_ENDPOINTS } from '../config/app-settings';
import { AgendaDia, AgendaSemana, Consulta, ConsultaRequest, Dentista, DiaDisponibilidade, Procedimento } from '../models/consulta.models';

/** Camada HTTP das consultas; o token Bearer é anexado pelo authInterceptor. */
@Injectable({ providedIn: 'root' })
export class ConsultasApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE_URL}${API_ENDPOINTS.consultas}`;

  listar(): Observable<Consulta[]> {
    return this.http.get<Consulta[]>(this.url);
  }

  /** Dias do mês (aaaa-MM) com indicação de horários livres para o procedimento `tipo` (padrão: avaliação). */
  disponibilidade(mes: string, dentistaId?: number, tipo?: string): Observable<DiaDisponibilidade[]> {
    return this.http.get<DiaDisponibilidade[]>(`${API_BASE_URL}${API_ENDPOINTS.disponibilidade}`, {
      params: { mes, ...(dentistaId ? { dentistaId } : {}), ...(tipo ? { tipo } : {}) },
    });
  }

  /** Catálogo de procedimentos com a duração de cada um. */
  procedimentos(): Observable<Procedimento[]> {
    return this.http.get<Procedimento[]>(`${API_BASE_URL}${API_ENDPOINTS.procedimentos}`);
  }

  /** Dentistas do consultório do paciente, para ele escolher com quem agendar. */
  dentistas(): Observable<Dentista[]> {
    return this.http.get<Dentista[]>(`${API_BASE_URL}${API_ENDPOINTS.dentistas}`);
  }

  /** Inícios livres (HH:mm) de um dia (aaaa-MM-dd) em que o procedimento `tipo` cabe (padrão: avaliação). */
  horarios(data: string, dentistaId?: number, tipo?: string): Observable<string[]> {
    return this.http.get<string[]>(`${API_BASE_URL}${API_ENDPOINTS.horarios}`, {
      params: { data, ...(dentistaId ? { dentistaId } : {}), ...(tipo ? { tipo } : {}) },
    });
  }

  /** Agenda completa de um dia (aaaa-MM-dd); só o dentista tem acesso. */
  agenda(data: string): Observable<AgendaDia> {
    return this.http.get<AgendaDia>(`${API_BASE_URL}${API_ENDPOINTS.agenda}`, { params: { data } });
  }

  /** Agenda da semana útil (segunda a sexta) que contém a data (aaaa-MM-dd); só o dentista tem acesso. */
  agendaSemana(data: string): Observable<AgendaSemana> {
    return this.http.get<AgendaSemana>(`${API_BASE_URL}${API_ENDPOINTS.agendaSemana}`, { params: { data } });
  }

  criar(dados: ConsultaRequest): Observable<Consulta> {
    return this.http.post<Consulta>(this.url, dados);
  }

  /** Cancelar exclui a consulta (204 sem corpo). */
  cancelar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
