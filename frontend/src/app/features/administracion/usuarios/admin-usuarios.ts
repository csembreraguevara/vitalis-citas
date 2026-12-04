import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormControl, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { NOMBRE_ROL } from '../../../core/navegacion';
import { MedicoAdmin, UsuarioAdmin } from '../../../core/models/admin.models';
import { AdminService } from '../../../core/services/admin.service';
import { AuthService } from '../../../core/services/auth.service';
import { claveSegura } from '../../registro-cuenta/validadores-cuenta';
import { ErrorFormulario, errorFormulario } from '../errores';

type EstadoVista = 'cargando' | 'listo' | 'error';
type Filtro = 'TODOS' | 'PERSONAL' | 'PACIENTE';

/**
 * Mantenimiento de usuarios (RF003): el administrador crea las cuentas del personal y las activa,
 * desactiva, desbloquea o les asigna una nueva contraseña. Reglas RN21 a RN24 en el backend.
 */
@Component({
  selector: 'app-admin-usuarios',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './admin-usuarios.html',
  styleUrl: '../admin-comun.scss',
})
export class AdminUsuarios implements OnInit {
  private readonly admin = inject(AdminService);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly yo = inject(AuthService).usuario()?.username ?? '';

  protected readonly estadoVista = signal<EstadoVista>('cargando');
  protected readonly errorCarga = signal('');
  protected readonly lista = signal<UsuarioAdmin[]>([]);
  protected readonly medicosSinCuenta = signal<MedicoAdmin[]>([]);
  protected readonly filtro = signal<Filtro>('PERSONAL');
  protected readonly creando = signal(false);
  protected readonly guardando = signal(false);
  protected readonly errorForm = signal<ErrorFormulario | null>(null);
  protected readonly procesandoId = signal<number | null>(null);
  protected readonly claveId = signal<number | null>(null);
  protected readonly aviso = signal<{ tipo: 'success' | 'danger'; texto: string } | null>(null);
  protected readonly nombreRol = NOMBRE_ROL;

  protected readonly visibles = computed(() =>
    this.lista().filter((u) =>
      this.filtro() === 'TODOS' ? true : this.filtro() === 'PACIENTE' ? u.rol === 'PACIENTE' : u.rol !== 'PACIENTE'),
  );
  protected readonly bloqueados = computed(() => this.lista().filter((u) => u.bloqueado).length);

  protected readonly form = this.fb.group({
    username: ['', [Validators.required, Validators.minLength(4), Validators.maxLength(100), Validators.pattern(/^[A-Za-z0-9._@-]+$/)]],
    password: ['', [Validators.required, claveSegura]],
    rol: ['RECEPCIONISTA' as 'RECEPCIONISTA' | 'MEDICO' | 'ADMIN', Validators.required],
    idMedico: [null as number | null],
  });
  protected readonly nuevaClave = new FormControl('', { nonNullable: true, validators: [Validators.required, claveSegura] });

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.estadoVista.set('cargando');
    this.admin.usuarios().subscribe({
      next: (l) => { this.lista.set(l); this.estadoVista.set('listo'); },
      error: (e) => { this.errorCarga.set(errorFormulario(e).mensaje); this.estadoVista.set('error'); },
    });
    this.admin.medicos().subscribe({ next: (m) => this.medicosSinCuenta.set(m.filter((x) => x.activo && !x.tieneCuenta)) });
  }

  protected invalido(campo: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[campo];
    return c.invalid && c.touched;
  }

  protected abrir(): void {
    this.creando.set(true);
    this.form.reset();
    this.errorForm.set(null);
    this.aviso.set(null);
  }

  protected crear(): void {
    this.form.markAllAsTouched();
    const v = this.form.getRawValue();
    if (this.form.invalid || (v.rol === 'MEDICO' && !v.idMedico)) {
      if (v.rol === 'MEDICO' && !v.idMedico) {
        this.errorForm.set({ mensaje: 'Elige el médico al que pertenece la cuenta.', detalles: [] });
      }
      return;
    }
    this.guardando.set(true);
    this.errorForm.set(null);
    this.admin
      .crearUsuario({ ...v, idMedico: v.rol === 'MEDICO' ? v.idMedico : null })
      .pipe(finalize(() => this.guardando.set(false)))
      .subscribe({
        next: (u) => {
          this.creando.set(false);
          this.aviso.set({ tipo: 'success', texto: `Cuenta ${u.username} creada. Entrégale su contraseña de forma segura.` });
          this.cargar();
        },
        error: (e) => this.errorForm.set(errorFormulario(e)),
      });
  }

  protected cambiarEstado(u: UsuarioAdmin, accion: 'activar' | 'desactivar' | 'desbloquear'): void {
    if (accion === 'desactivar' && !confirm(`¿Desactivar la cuenta ${u.username}? Ya no podrá iniciar sesión.`)) {
      return;
    }
    this.procesandoId.set(u.id);
    this.aviso.set(null);
    this.admin
      .cambiarEstadoUsuario(u.id, accion)
      .pipe(finalize(() => this.procesandoId.set(null)))
      .subscribe({
        next: (r) => {
          this.lista.update((l) => l.map((x) => (x.id === r.id ? { ...r, vinculo: x.vinculo } : x)));
          const texto = { activar: 'activada', desactivar: 'desactivada', desbloquear: 'desbloqueada' }[accion];
          this.aviso.set({ tipo: 'success', texto: `Cuenta ${u.username} ${texto}.` });
        },
        error: (e) => this.aviso.set({ tipo: 'danger', texto: errorFormulario(e).mensaje }),
      });
  }

  protected abrirClave(u: UsuarioAdmin): void {
    this.claveId.set(u.id);
    this.nuevaClave.reset();
    this.aviso.set(null);
  }

  protected guardarClave(u: UsuarioAdmin): void {
    this.nuevaClave.markAsTouched();
    if (this.nuevaClave.invalid) {
      return;
    }
    this.procesandoId.set(u.id);
    this.admin
      .cambiarClave(u.id, this.nuevaClave.value)
      .pipe(finalize(() => this.procesandoId.set(null)))
      .subscribe({
        next: (r) => {
          this.claveId.set(null);
          this.lista.update((l) => l.map((x) => (x.id === r.id ? { ...r, vinculo: x.vinculo } : x)));
          this.aviso.set({ tipo: 'success', texto: `Nueva contraseña asignada a ${u.username}.` });
        },
        error: (e) => this.aviso.set({ tipo: 'danger', texto: errorFormulario(e).mensaje }),
      });
  }
}
