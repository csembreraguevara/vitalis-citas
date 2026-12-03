import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, Observable } from 'rxjs';

import { horaCorta } from '../../../core/formato';
import { mensajeDeError } from '../../../core/http/mensaje-error';
import { Horario, MedicoAdmin } from '../../../core/models/admin.models';
import { AdminService } from '../../../core/services/admin.service';
import { ErrorFormulario, errorFormulario } from '../errores';
import { aMinutos, bloqueQueChoca, DIAS, nombreDia, rangoValido } from '../horario';

/**
 * Horario semanal de un médico (RF007).
 * Comunicación entre componentes:
 * - Entrada `medico`: el médico elegido en la tabla de AdminMedicos.
 * - Entrada `duracionMin`: duración de la cita de su especialidad (RN13).
 * - Salida `cerrado`: avisa al padre para que oculte el panel.
 *
 * Las reglas de cruce y largo mínimo se revisan aquí para avisar antes de
 * enviar, y el backend las vuelve a revisar (además de RN15 con las citas).
 */
@Component({
  selector: 'app-horario-medico',
  imports: [ReactiveFormsModule],
  templateUrl: './horario-medico.html',
  styleUrl: '../admin-comun.scss',
})
export class HorarioMedico {
  readonly medico = input.required<MedicoAdmin>();
  readonly duracionMin = input(30);
  readonly cerrado = output<void>();

  private readonly admin = inject(AdminService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly cargando = signal(true);
  protected readonly errorCarga = signal('');
  protected readonly bloques = signal<Horario[]>([]);
  /** null = agregando un bloque nuevo; número = id del bloque que se edita. */
  protected readonly editandoId = signal<number | null>(null);
  protected readonly guardando = signal(false);
  protected readonly errorForm = signal<ErrorFormulario | null>(null);
  protected readonly procesandoId = signal<number | null>(null);

  protected readonly dias = DIAS;
  protected readonly nombreDia = nombreDia;
  protected readonly horaCorta = horaCorta;

  /** Bloques agrupados por día para la vista semanal. */
  protected readonly semana = computed(() =>
    DIAS.map((dia) => ({
      ...dia,
      bloques: this.bloques().filter((b) => b.diaSemana === dia.valor),
    })),
  );

  protected readonly horasSemanales = computed(() => {
    const minutos = this.bloques().reduce(
      (total, b) => total + aMinutos(b.horaFin) - aMinutos(b.horaInicio),
      0,
    );
    return Math.round((minutos / 60) * 10) / 10;
  });

  protected readonly form = this.fb.group(
    {
      diaSemana: [1, Validators.required],
      horaInicio: ['08:00', Validators.required],
      horaFin: ['13:00', Validators.required],
    },
    { validators: rangoValido(() => this.duracionMin()) },
  );

  constructor() {
    // Cada vez que el padre cambia de médico, se recarga su horario.
    effect(() => {
      const id = this.medico().id;
      untracked(() => {
        this.nuevoBloque();
        this.cargar(id);
      });
    });
  }

  protected cargar(idMedico = this.medico().id): void {
    this.cargando.set(true);
    this.errorCarga.set('');
    this.admin
      .horarios(idMedico)
      .pipe(finalize(() => this.cargando.set(false)))
      .subscribe({
        next: (lista) => this.bloques.set(lista),
        error: (error) => this.errorCarga.set(mensajeDeError(error)),
      });
  }

  protected nuevoBloque(): void {
    this.editandoId.set(null);
    this.errorForm.set(null);
    this.form.reset({ diaSemana: 1, horaInicio: '08:00', horaFin: '13:00' });
  }

  protected editar(bloque: Horario): void {
    this.editandoId.set(bloque.id);
    this.errorForm.set(null);
    this.form.reset({
      diaSemana: bloque.diaSemana,
      horaInicio: horaCorta(bloque.horaInicio),
      horaFin: horaCorta(bloque.horaFin),
    });
  }

  protected guardar(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const v = this.form.getRawValue();
    const datos = { diaSemana: Number(v.diaSemana), horaInicio: v.horaInicio, horaFin: v.horaFin };

    const choque = bloqueQueChoca(datos, this.bloques(), this.editandoId());
    if (choque) {
      this.errorForm.set({
        mensaje: `Se cruza con el bloque del ${nombreDia(choque.diaSemana).toLowerCase()} ${horaCorta(choque.horaInicio)}–${horaCorta(choque.horaFin)}.`,
        detalles: [],
      });
      return;
    }

    const id = this.editandoId();
    const peticion: Observable<Horario> =
      id === null
        ? this.admin.agregarHorario(this.medico().id, datos)
        : this.admin.actualizarHorario(id, datos);

    this.guardando.set(true);
    this.errorForm.set(null);
    peticion.pipe(finalize(() => this.guardando.set(false))).subscribe({
      next: (guardado) => {
        this.bloques.update((lista) =>
          [...lista.filter((b) => b.id !== guardado.id), guardado].sort(
            (a, b) => a.diaSemana - b.diaSemana || a.horaInicio.localeCompare(b.horaInicio),
          ),
        );
        this.nuevoBloque();
      },
      error: (error) => this.errorForm.set(errorFormulario(error)),
    });
  }

  protected quitar(bloque: Horario): void {
    const texto = `${nombreDia(bloque.diaSemana)} ${horaCorta(bloque.horaInicio)}–${horaCorta(bloque.horaFin)}`;
    if (!confirm(`¿Quitar el bloque ${texto}?`)) {
      return;
    }
    this.procesandoId.set(bloque.id);
    this.errorForm.set(null);
    this.admin
      .quitarHorario(bloque.id)
      .pipe(finalize(() => this.procesandoId.set(null)))
      .subscribe({
        next: () => {
          this.bloques.update((lista) => lista.filter((b) => b.id !== bloque.id));
          if (this.editandoId() === bloque.id) {
            this.nuevoBloque();
          }
        },
        error: (error) => this.errorForm.set(errorFormulario(error)),
      });
  }
}
