import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, Observable } from 'rxjs';

import { mensajeDeError } from '../../../core/http/mensaje-error';
import { EspecialidadAdmin, MedicoAdmin } from '../../../core/models/admin.models';
import { AdminService } from '../../../core/services/admin.service';
import { ErrorFormulario, errorFormulario } from '../errores';
import { HorarioMedico } from '../horario-medico/horario-medico';

type EstadoVista = 'cargando' | 'listo' | 'error';

/**
 * Mantenimiento de médicos (RF006) y acceso a su horario semanal (RF007).
 * El horario se edita en el componente hijo HorarioMedico, que recibe el
 * médico con input() y avisa con output() cuando se cierra.
 */
@Component({
  selector: 'app-admin-medicos',
  imports: [ReactiveFormsModule, FormsModule, HorarioMedico],
  templateUrl: './admin-medicos.html',
  styleUrl: '../admin-comun.scss',
})
export class AdminMedicos implements OnInit {
  private readonly admin = inject(AdminService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly estadoVista = signal<EstadoVista>('cargando');
  protected readonly errorCarga = signal('');
  protected readonly medicos = signal<MedicoAdmin[]>([]);
  protected readonly especialidades = signal<EspecialidadAdmin[]>([]);
  protected readonly filtroEspecialidad = signal<number | null>(null);
  protected readonly busqueda = signal('');

  /** null = formulario cerrado; 0 = nuevo; >0 = id que se edita. */
  protected readonly editando = signal<number | null>(null);
  protected readonly guardando = signal(false);
  protected readonly errorForm = signal<ErrorFormulario | null>(null);
  protected readonly procesandoId = signal<number | null>(null);
  protected readonly aviso = signal<{ tipo: 'success' | 'danger'; texto: string } | null>(null);

  /** Médico cuyo horario se está viendo. */
  protected readonly conHorario = signal<MedicoAdmin | null>(null);

  protected readonly activas = computed(() => this.especialidades().filter((e) => e.activo));

  protected readonly visibles = computed(() => {
    const texto = this.busqueda().trim().toLowerCase();
    const filtro = this.filtroEspecialidad();
    return this.medicos().filter(
      (m) =>
        (filtro === null || m.idEspecialidad === filtro) &&
        (!texto || m.nombreCompleto.toLowerCase().includes(texto) || m.cmp.includes(texto)),
    );
  });

  /** Duración de cita del médico con horario abierto (para validar el largo del bloque). */
  protected readonly duracionHorario = computed(() => {
    const medico = this.conHorario();
    return this.especialidades().find((e) => e.id === medico?.idEspecialidad)?.duracionCitaMin ?? 30;
  });

  protected readonly form = this.fb.group({
    cmp: ['', [Validators.required, Validators.pattern(/^\d{4,6}$/)]],
    nombres: ['', [Validators.required, Validators.maxLength(80)]],
    apellidos: ['', [Validators.required, Validators.maxLength(80)]],
    idEspecialidad: [0, Validators.min(1)],
    consultorio: ['', [Validators.required, Validators.maxLength(30)]],
    telefono: ['', Validators.pattern(/^9\d{8}$/)],
    email: ['', [Validators.email, Validators.maxLength(120)]],
  });

  ngOnInit(): void {
    this.admin.especialidades().subscribe({
      next: (lista) => this.especialidades.set(lista),
      error: () => this.especialidades.set([]),
    });
    this.cargar();
  }

  protected cargar(): void {
    this.estadoVista.set('cargando');
    this.admin.medicos().subscribe({
      next: (lista) => {
        this.medicos.set(lista);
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

  protected nuevo(): void {
    this.form.reset({
      cmp: '',
      nombres: '',
      apellidos: '',
      idEspecialidad: this.filtroEspecialidad() ?? 0,
      consultorio: '',
      telefono: '',
      email: '',
    });
    this.abrir(0);
  }

  protected editar(medico: MedicoAdmin): void {
    this.form.reset({
      cmp: medico.cmp,
      nombres: medico.nombres,
      apellidos: medico.apellidos,
      idEspecialidad: medico.idEspecialidad,
      consultorio: medico.consultorio,
      telefono: medico.telefono ?? '',
      email: medico.email ?? '',
    });
    this.abrir(medico.id);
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
    const v = this.form.getRawValue();
    const datos = {
      cmp: v.cmp,
      nombres: v.nombres,
      apellidos: v.apellidos,
      idEspecialidad: Number(v.idEspecialidad),
      consultorio: v.consultorio,
      telefono: v.telefono || null,
      email: v.email || null,
    };
    const peticion = id === 0 ? this.admin.crearMedico(datos) : this.admin.actualizarMedico(id, datos);

    this.guardando.set(true);
    this.errorForm.set(null);
    peticion.pipe(finalize(() => this.guardando.set(false))).subscribe({
      next: (guardado) => {
        this.reemplazar(guardado, id === 0);
        this.aviso.set({
          tipo: 'success',
          texto:
            id === 0
              ? `Médico ${guardado.nombreCompleto} registrado. Ahora agrégale su horario.`
              : `Datos de ${guardado.nombreCompleto} actualizados.`,
        });
        this.cerrar();
        if (id === 0) {
          this.conHorario.set(guardado);
        }
      },
      error: (error) => this.errorForm.set(errorFormulario(error)),
    });
  }

  protected verHorario(medico: MedicoAdmin): void {
    this.cerrar();
    this.conHorario.set(medico);
  }

  protected darDeBaja(medico: MedicoAdmin): void {
    if (!confirm(`¿Dar de baja a ${medico.nombreCompleto}? Ya no se le podrán reservar citas.`)) {
      return;
    }
    this.ejecutar(medico, this.admin.bajaMedico(medico.id), 'dado de baja');
  }

  protected reactivar(medico: MedicoAdmin): void {
    this.ejecutar(medico, this.admin.reactivarMedico(medico.id), 'reactivado');
  }

  private abrir(id: number): void {
    this.errorForm.set(null);
    this.aviso.set(null);
    this.conHorario.set(null);
    this.editando.set(id);
    setTimeout(() => document.getElementById('med-cmp')?.focus());
  }

  private ejecutar(medico: MedicoAdmin, peticion: Observable<MedicoAdmin>, accion: string): void {
    this.procesandoId.set(medico.id);
    this.aviso.set(null);
    peticion.pipe(finalize(() => this.procesandoId.set(null))).subscribe({
      next: (actualizado) => {
        this.reemplazar(actualizado, false);
        this.aviso.set({ tipo: 'success', texto: `${actualizado.nombreCompleto} ${accion}.` });
      },
      error: (error) => this.aviso.set({ tipo: 'danger', texto: mensajeDeError(error) }),
    });
  }

  private reemplazar(medico: MedicoAdmin, esNuevo: boolean): void {
    this.medicos.update((lista) =>
      (esNuevo ? [...lista, medico] : lista.map((m) => (m.id === medico.id ? medico : m))).sort(
        (a, b) => a.apellidos.localeCompare(b.apellidos, 'es'),
      ),
    );
  }
}
