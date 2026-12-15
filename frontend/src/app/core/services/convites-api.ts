import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL, API_ENDPOINTS } from '../config/app-settings';
import { ConviteCriado, ConviteResumo } from '../models/convite.models';

/** Camada HTTP dos convites de dentista; o token Bearer é anexado pelo authInterceptor. */
@Injectable({ providedIn: 'root' })
export class ConvitesApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE_URL}${API_ENDPOINTS.convites}`;

  criar(): Observable<ConviteCriado> {
    return this.http.post<ConviteCriado>(this.url, {});
  }

  listar(): Observable<ConviteResumo[]> {
    return this.http.get<ConviteResumo[]>(this.url);
  }

  /** Apaga o convite de vez (204 sem corpo). */
  excluir(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
