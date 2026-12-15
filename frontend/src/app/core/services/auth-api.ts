import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL, API_ENDPOINTS } from '../config/app-settings';
import {
  BuscaConsultorios,
  ConsultoriosPagina,
  ConviteInfo,
  CurrentUser,
  LoginRequest, LoginResponse, RegistrationRequest,
  RegistrationResponse,
} from '../models/auth.models';

/** Única camada que conhece as URLs e os contratos HTTP do backend. */
@Injectable({ providedIn: 'root' })
export class AuthApi {
  private readonly http = inject(HttpClient);

  login(dados: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${API_BASE_URL}${API_ENDPOINTS.login}`, dados);
  }

  /** Exige token Bearer (anexado pelo authInterceptor). */
  me(): Observable<CurrentUser> {
    return this.http.get<CurrentUser>(`${API_BASE_URL}${API_ENDPOINTS.me}`);
  }

  /** Cidades atendidas (público: o cadastro acontece antes do login). */
  cidades(): Observable<string[]> {
    return this.http.get<string[]>(`${API_BASE_URL}${API_ENDPOINTS.cidades}`);
  }

  /** Busca pública de consultórios de uma cidade, paginada e ordenada por nome. */
  consultorios({ cidade, busca, pagina = 0, tamanho }: BuscaConsultorios): Observable<ConsultoriosPagina> {
    let params = new HttpParams().set('cidade', cidade).set('pagina', pagina);
    if (busca) params = params.set('busca', busca);
    if (tamanho) params = params.set('tamanho', tamanho);
    return this.http.get<ConsultoriosPagina>(`${API_BASE_URL}${API_ENDPOINTS.consultorios}`, { params });
  }

  /** Consulta pública do link de convite (404 para inexistente, vencido ou usado). */
  convite(token: string): Observable<ConviteInfo> {
    return this.http.get<ConviteInfo>(`${API_BASE_URL}${API_ENDPOINTS.convitePublico}/${encodeURIComponent(token)}`);
  }

  cadastrar(dados: RegistrationRequest): Observable<RegistrationResponse> {
    return this.http.post<RegistrationResponse>(`${API_BASE_URL}${API_ENDPOINTS.cadastro}`, dados);
  }
}
