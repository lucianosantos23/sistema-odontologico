import { Component, computed, inject } from '@angular/core';
import { Router } from '@angular/router';
import { APP_ROUTES } from '../../core/config/app-settings';
import { AuthService } from '../../core/services/auth.service';

/** Painel pós-login: valida a sessão (GET /api/auth/me) e leva às consultas ou ao logout. */
@Component({
  selector: 'app-inicio',
  templateUrl: './inicio.html',
  styleUrl: './inicio.css',
})
export class Inicio {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly user = this.auth.user;
  protected readonly novaConsultaRoute = `/${APP_ROUTES.novaConsulta}`;
  // O dentista vê a agenda do dia; o paciente, as próprias consultas
  protected readonly isDentista = this.auth.isDentista;
  protected readonly convitesRoute = `/${APP_ROUTES.convites}`;
  protected readonly consultasRoute = computed(() =>
    this.auth.isDentista() ? `/${APP_ROUTES.agenda}` : `/${APP_ROUTES.consultas}`,
  );
  protected readonly consultasSub = computed(() =>
    this.auth.isDentista() ? 'Confira os horários do dia e os pacientes.' : 'Confira ou cancele o que já está marcado.',
  );

  constructor() {
    // Erros 401 já são tratados pelo authInterceptor (volta ao login)
    this.auth.loadUser().subscribe({ error: () => undefined });
  }

  protected irPara(rota: string): void {
    this.router.navigateByUrl(rota);
  }

  protected logout(): void {
    this.auth.logout();
  }
}
