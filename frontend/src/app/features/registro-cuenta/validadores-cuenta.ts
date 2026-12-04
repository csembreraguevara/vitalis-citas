import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** RN18: al menos 8 caracteres (máximo 72, límite de BCrypt) con letras y números. */
export const claveSegura: ValidatorFn = (control: AbstractControl<string>): ValidationErrors | null => {
  const clave = control.value ?? '';
  if (!clave) {
    return null; // de eso se encarga Validators.required
  }
  return /^(?=.*[A-Za-z])(?=.*\d).{8,72}$/.test(clave) ? null : { claveDebil: true };
};

/** Validador de grupo: la confirmación debe ser igual a la contraseña. */
export const clavesIguales: ValidatorFn = (grupo: AbstractControl): ValidationErrors | null => {
  const clave = grupo.get('password')?.value;
  const confirmacion = grupo.get('confirmacion')?.value;
  return confirmacion && clave !== confirmacion ? { clavesDistintas: true } : null;
};

/** Fecha local "yyyy-MM-dd": la fecha de nacimiento no puede ser futura. */
export const noFutura: ValidatorFn = (control: AbstractControl<string>): ValidationErrors | null => {
  const hoy = new Date();
  const iso = `${hoy.getFullYear()}-${String(hoy.getMonth() + 1).padStart(2, '0')}-${String(hoy.getDate()).padStart(2, '0')}`;
  return control.value && control.value > iso ? { futura: true } : null;
};
