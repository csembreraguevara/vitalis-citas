import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { mensajeDeError } from '../../core/http/mensaje-error';
import { ErrorResponse } from '../../core/models/auth.models';
import { AuthService } from '../../core/services/auth.service';
import { claveSegura, clavesIguales, noFutura } from './validadores-cuenta';

/**
 * Autoregistro del paciente (RF001, CU002). Usa el mismo diseño que el inicio de sesión.
 * Si recepción ya registró al paciente con su DNI, el backend enlaza la cuenta cuando el correo coincide.
 */
@Component({
  selector: 'app-registro-cuenta',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './registro-cuenta.html',
  styleUrls: ['../login/login.scss', './registro-cuenta.scss'],
})
export class RegistroCuenta {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly form = inject(NonNullableFormBuilder).group(
    {
      dni: ['', [Validators.required, Validators.pattern(/^\d{8}$/)]],
      nombres: ['', [Validators.required, Validators.maxLength(80)]],
      apellidos: ['', [Validators.required, Validators.maxLength(80)]],
      fechaNacimiento: ['', [Validators.required, noFutura]],
      sexo: ['' as '' | 'F' | 'M', Validators.required],
      telefono: ['', Validators.pattern(/^9\d{8}$/)],
      email: ['', [Validators.required, Validators.email, Validators.maxLength(100)]],
      password: ['', [Validators.required, claveSegura]],
      confirmacion: ['', Validators.required],
    },
    { validators: clavesIguales },
  );

  protected readonly enviando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly detalles = signal<string[]>([]);
  protected readonly verClave = signal(false);

  protected invalido(campo: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[campo];
    return control.invalid && control.touched;
  }

  protected confirmacionInvalida(): boolean {
    const control = this.form.controls.confirmacion;
    return control.touched && (control.invalid || this.form.hasError('clavesDistintas'));
  }

  protected crear(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const { confirmacion, telefono, sexo, ...datos } = this.form.getRawValue();
    this.enviando.set(true);
    this.error.set(null);
    this.detalles.set([]);
    this.auth
      .registrar({ ...datos, sexo: sexo as 'F' | 'M', telefono: telefono || undefined })
      .pipe(finalize(() => this.enviando.set(false)))
      .subscribe({
        next: () => this.router.navigate(['/panel']),
        error: (error) => {
          this.error.set(mensajeDeError(error));
          if (error instanceof HttpErrorResponse) {
            this.detalles.set((error.error as Partial<ErrorResponse> | null)?.detalles ?? []);
          }
        },
      });
  }
}
