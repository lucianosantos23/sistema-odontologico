import { Routes } from '@angular/router';
import { APP_ROUTES } from './core/config/app-settings';
import { Agenda } from './pages/agenda/agenda';
import { Convites } from './pages/convites/convites';
import { Cadastro } from './pages/cadastro/cadastro';
import { authGuard, dentistaGuard, guestGuard } from './core/guards/auth.guard';
import { ConsultasLista } from './pages/consultas/consultas-lista/consultas-lista';
import { ConsultaNova } from './pages/consultas/consulta-nova/consulta-nova';
import { Inicio } from './pages/inicio/inicio';
import { Login } from './pages/login/login';

export const routes: Routes = [
  { path: APP_ROUTES.login, component: Login, title: 'Entrar · LF Odontologia', canActivate: [guestGuard] },
  { path: APP_ROUTES.cadastro, component: Cadastro, title: 'Cadastro · LF Odontologia', canActivate: [guestGuard] },
  // Novas páginas autenticadas devem usar canActivate: [authGuard].
  { path: APP_ROUTES.afterLogin, component: Inicio, title: 'Início · LF Odontologia', canActivate: [authGuard] },
  { path: APP_ROUTES.novaConsulta, component: ConsultaNova, title: 'Nova consulta · LF Odontologia', canActivate: [authGuard] },
  { path: APP_ROUTES.consultas, component: ConsultasLista, title: 'Consultas · LF Odontologia', canActivate: [authGuard] },
  { path: APP_ROUTES.agenda, component: Agenda, title: 'Agenda · LF Odontologia', canActivate: [authGuard, dentistaGuard] },
  { path: APP_ROUTES.convites, component: Convites, title: 'Convites · LF Odontologia', canActivate: [authGuard, dentistaGuard] },
  { path: `${APP_ROUTES.convite}/:token`, component: Cadastro, title: 'Convite · LF Odontologia', canActivate: [guestGuard] },
  { path: '', pathMatch: 'full', redirectTo: APP_ROUTES.login },
  { path: '**', redirectTo: APP_ROUTES.login },
];
