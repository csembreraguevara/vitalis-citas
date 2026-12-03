import { Component, signal } from '@angular/core';

import { AdminEspecialidades } from './especialidades/admin-especialidades';
import { AdminMedicos } from './medicos/admin-medicos';

type Pestana = 'especialidades' | 'medicos';

/**
 * Mantenimiento del administrador (RF005, RF006, RF007).
 * Cada pestaña es un componente independiente; el horario semanal se
 * administra desde la ficha de cada médico.
 */
@Component({
  selector: 'app-administracion',
  imports: [AdminEspecialidades, AdminMedicos],
  templateUrl: './administracion.html',
})
export class Administracion {
  protected readonly pestana = signal<Pestana>('especialidades');
}
