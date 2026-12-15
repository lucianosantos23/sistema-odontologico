import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { APP_ROUTES } from '../../core/config/app-settings';
import { ConviteResumo, StatusConvite } from '../../core/models/convite.models';
import { parseConsultaError } from '../../core/services/api-error';
import { ConvitesApi } from '../../core/services/convites-api';

const ROTULO_STATUS: Record<StatusConvite, string> = {
  ATIVO: 'Ativo',
  USADO: 'Usado',
  EXPIRADO: 'Expirado',
};

/** Convites de dentista: gera um link de uso único para outro dentista entrar no consultório. */
@Component({
  selector: 'app-convites',
  imports: [DatePipe],
  templateUrl: './convites.html',
  styleUrls: ['../../shared/page.css', './convites.css'],
})
export class Convites {
  private readonly api = inject(ConvitesApi);
  private readonly router = inject(Router);

  protected readonly convites = signal<ConviteResumo[]>([]);
  protected readonly carregando = signal(true);
  protected readonly erro = signal<string | null>(null);
  protected readonly gerando = signal(false);

  /** Link recém-gerado: o token só existe na resposta da criação, então é mostrado agora ou nunca. */
  protected readonly linkNovo = signal<string | null>(null);
  protected readonly expiraNovo = signal<string | null>(null);
  protected readonly copiado = signal<boolean | null>(null);

  protected readonly confirmandoId = signal<number | null>(null);
  protected readonly excluindo = signal(false);

  constructor() {
    this.carregar();
  }

  protected rotulo(status: StatusConvite): string {
    return ROTULO_STATUS[status];
  }

  protected carregar(): void {
    this.carregando.set(true);
    this.erro.set(null);
    this.api
      .listar()
      .pipe(finalize(() => this.carregando.set(false)))
      .subscribe({
        next: (lista) => this.convites.set(lista),
        error: (err) => this.erro.set(parseConsultaError(err).message),
      });
  }

  protected gerar(): void {
    if (this.gerando()) return;
    this.gerando.set(true);
    this.erro.set(null);
    this.copiado.set(null);
    this.api
      .criar()
      .pipe(finalize(() => this.gerando.set(false)))
      .subscribe({
        next: (criado) => {
          this.linkNovo.set(`${location.origin}/${APP_ROUTES.convite}/${criado.token}`);
          this.expiraNovo.set(criado.expiraEm);
          this.carregar();
        },
        error: (err) => this.erro.set(parseConsultaError(err).message),
      });
  }

  protected async copiar(campo: HTMLInputElement): Promise<void> {
    try {
      await navigator.clipboard.writeText(campo.value);
      this.copiado.set(true);
    } catch {
      // Sem permissão/HTTPS: seleciona o texto para o usuário copiar com Ctrl+C
      campo.select();
      this.copiado.set(false);
    }
  }

  protected pedirExclusao(id: number): void {
    this.confirmandoId.set(id);
  }

  protected desistir(): void {
    this.confirmandoId.set(null);
  }

  protected excluir(id: number): void {
    if (this.excluindo()) return;
    this.excluindo.set(true);
    this.api
      .excluir(id)
      .pipe(finalize(() => this.excluindo.set(false)))
      .subscribe({
        next: () => {
          this.confirmandoId.set(null);
          this.carregar();
        },
        error: (err) => {
          this.confirmandoId.set(null);
          this.erro.set(parseConsultaError(err).message);
        },
      });
  }

  protected voltar(): void {
    this.router.navigateByUrl(`/${APP_ROUTES.afterLogin}`);
  }
}
