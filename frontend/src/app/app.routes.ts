import { Routes } from '@angular/router';

import { authGuard, invitadoGuard } from './core/guards/auth.guard';
import { rolGuard } from './core/guards/rol.guard';
import { Login } from './features/login/login';
import { Panel } from './features/panel/panel';
import { SinPermiso } from './features/sin-permiso/sin-permiso';
import { Shell } from './layout/shell/shell';

export const routes: Routes = [
  {
    path: 'login',
    component: Login,
    canActivate: [invitadoGuard],
    title: 'Iniciar sesión · Clínica Vitalis',
  },
  {
    // RF001: autoregistro del paciente (solo sin sesión iniciada).
    path: 'registro',
    loadComponent: () =>
      import('./features/registro-cuenta/registro-cuenta').then((m) => m.RegistroCuenta),
    canActivate: [invitadoGuard],
    title: 'Crear cuenta · Clínica Vitalis',
  },
  {
    // Todas las páginas privadas comparten el layout (barra + menú).
    path: '',
    component: Shell,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'panel' },
      { path: 'panel', component: Panel, title: 'Inicio · Clínica Vitalis' },
      {
        path: 'reservar',
        loadComponent: () => import('./features/reservar/reservar').then((m) => m.Reservar),
        canActivate: [rolGuard],
        data: { roles: ['PACIENTE', 'RECEPCIONISTA'] },
        title: 'Reservar cita · Clínica Vitalis',
      },
      {
        path: 'mis-citas',
        loadComponent: () => import('./features/mis-citas/mis-citas').then((m) => m.MisCitas),
        canActivate: [rolGuard],
        data: { roles: ['PACIENTE'] },
        title: 'Mis citas · Clínica Vitalis',
      },
      {
        path: 'agenda',
        loadComponent: () => import('./features/agenda/agenda').then((m) => m.Agenda),
        canActivate: [rolGuard],
        data: { roles: ['RECEPCIONISTA', 'MEDICO', 'ADMIN'] },
        title: 'Agenda del día · Clínica Vitalis',
      },
      {
        path: 'reportes',
        loadComponent: () => import('./features/reportes/reportes').then((m) => m.Reportes),
        canActivate: [rolGuard],
        data: { roles: ['ADMIN'] },
        title: 'Reportes · Clínica Vitalis',
      },
      {
        path: 'administracion',
        loadComponent: () =>
          import('./features/administracion/administracion').then((m) => m.Administracion),
        canActivate: [rolGuard],
        data: { roles: ['ADMIN'] },
        title: 'Administración · Clínica Vitalis',
      },
      { path: 'sin-permiso', component: SinPermiso, title: 'Sin permiso · Clínica Vitalis' },
    ],
  },
  { path: '**', redirectTo: '' },
];
