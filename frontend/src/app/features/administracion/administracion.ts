import { Component, signal } from '@angular/core';

import { AdminEspecialidades } from './especialidades/admin-especialidades';
import { AdminMedicos } from './medicos/admin-medicos';
import { AdminUsuarios } from './usuarios/admin-usuarios';

type Pestana = 'especialidades' | 'medicos' | 'usuarios';

/**
 * Mantenimiento del administrador (RF005, RF006, RF007) y de las cuentas de usuario (RF003).
 * Cada pestaña es un componente independiente; el horario semanal se
 * administra desde la ficha de cada médico.
 */
@Component({
  selector: 'app-administracion',
  imports: [AdminEspecialidades, AdminMedicos, AdminUsuarios],
  templateUrl: './administracion.html',
})
export class Administracion {
  protected readonly pestana = signal<Pestana>('especialidades');
}
