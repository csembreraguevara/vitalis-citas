import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, Observable } from 'rxjs';

import { mensajeDeError } from '../../../core/http/mensaje-error';
import { EspecialidadAdmin } from '../../../core/models/admin.models';
import { AdminService } from '../../../core/services/admin.service';
import { ErrorFormulario, errorFormulario } from '../errores';

type EstadoVista = 'cargando' | 'listo' | 'error';

/**
 * Mantenimiento de especialidades (RF005): listar, crear, modificar,
 * dar de baja (baja lógica) y reactivar. Las reglas RN07–RN09 las decide el
 * backend; aquí se muestran sus mensajes tal cual.
 */
@Component({
  selector: 'app-admin-especialidades',
  imports: [ReactiveFormsModule],
  templateUrl: './admin-especialidades.html',
  styleUrl: '../admin-comun.scss',
})
export class AdminEspecialidades implements OnInit {
  private readonly admin = inject(AdminService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly estadoVista = signal<EstadoVista>('cargando');
  protected readonly errorCarga = signal('');
  protected readonly lista = signal<EspecialidadAdmin[]>([]);
  protected readonly verInactivas = signal(false);

  /** null = formulario cerrado; 0 = nueva; >0 = id que se edita. */
  protected readonly editando = signal<number | null>(null);
  protected readonly guardando = signal(false);
  protected readonly errorForm = signal<ErrorFormulario | null>(null);
  protected readonly procesandoId = signal<number | null>(null);
  protected readonly aviso = signal<{ tipo: 'success' | 'danger'; texto: string } | null>(null);

  protected readonly visibles = computed(() =>
    this.verInactivas() ? this.lista() : this.lista().filter((e) => e.activo),
  );
  protected readonly inactivas = computed(() => this.lista().filter((e) => !e.activo).length);

  protected readonly form = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(60)]],
    descripcion: ['', Validators.maxLength(250)],
    duracionCitaMin: [30, [Validators.required, Validators.min(10), Validators.max(120)]],
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.estadoVista.set('cargando');
    this.admin.especialidades().subscribe({
      next: (lista) => {
        this.lista.set(lista);
        this.estadoVista.set('listo');
      },
      error: (error) => {
        this.errorCarga.set(mensajeDeError(error));
        this.estadoVista.set('error');
      },
    });
  }

  protected invalido(campo: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[campo];
    return control.invalid && control.touched;
  }

  protected nueva(): void {
    this.form.reset({ nombre: '', descripcion: '', duracionCitaMin: 30 });
    this.abrir(0);
  }

  protected editar(especialidad: EspecialidadAdmin): void {
    this.form.reset({
      nombre: especialidad.nombre,
      descripcion: especialidad.descripcion ?? '',
      duracionCitaMin: especialidad.duracionCitaMin,
    });
    this.abrir(especialidad.id);
  }

  protected cerrar(): void {
    this.editando.set(null);
    this.errorForm.set(null);
  }

  protected guardar(): void {
    this.form.markAllAsTouched();
    const id = this.editando();
    if (this.form.invalid || id === null) {
      return;
    }
    const valores = this.form.getRawValue();
    const datos = {
      nombre: valores.nombre,
      descripcion: valores.descripcion || null,
      duracionCitaMin: Number(valores.duracionCitaMin),
    };
    const peticion =
      id === 0 ? this.admin.crearEspecialidad(datos) : this.admin.actualizarEspecialidad(id, datos);

    this.guardando.set(true);
    this.errorForm.set(null);
    peticion.pipe(finalize(() => this.guardando.set(false))).subscribe({
      next: (guardada) => {
        this.reemplazar(guardada, id === 0);
        this.aviso.set({
          tipo: 'success',
          texto: `Especialidad «${guardada.nombre}» ${id === 0 ? 'creada' : 'actualizada'}.`,
        });
        this.cerrar();
      },
      error: (error) => this.errorForm.set(errorFormulario(error)),
    });
  }

  protected darDeBaja(especialidad: EspecialidadAdmin): void {
    if (!confirm(`¿Dar de baja «${especialidad.nombre}»? Dejará de aparecer para reservar.`)) {
      return;
    }
    this.ejecutar(especialidad, this.admin.bajaEspecialidad(especialidad.id), 'dada de baja');
  }

  protected reactivar(especialidad: EspecialidadAdmin): void {
    this.ejecutar(especialidad, this.admin.reactivarEspecialidad(especialidad.id), 'reactivada');
  }

  private abrir(id: number): void {
    this.errorForm.set(null);
    this.aviso.set(null);
    this.editando.set(id);
    setTimeout(() => document.getElementById('esp-nombre')?.focus());
  }

  private ejecutar(
    especialidad: EspecialidadAdmin,
    peticion: Observable<EspecialidadAdmin>,
    accion: string,
  ): void {
    this.procesandoId.set(especialidad.id);
    this.aviso.set(null);
    peticion.pipe(finalize(() => this.procesandoId.set(null))).subscribe({
      next: (actualizada) => {
        this.reemplazar(actualizada, false);
        this.aviso.set({ tipo: 'success', texto: `Especialidad «${actualizada.nombre}» ${accion}.` });
      },
      error: (error) => this.aviso.set({ tipo: 'danger', texto: mensajeDeError(error) }),
    });
  }

  private reemplazar(especialidad: EspecialidadAdmin, esNueva: boolean): void {
    this.lista.update((lista) =>
      (esNueva
        ? [...lista, especialidad]
        : lista.map((e) => (e.id === especialidad.id ? especialidad : e))
      ).sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')),
    );
  }
}
