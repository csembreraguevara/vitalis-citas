import { AbstractControl, ValidationErrors } from '@angular/forms';

import { Horario } from '../../core/models/admin.models';

/** Días de la semana como los guarda el backend (ISO-8601: 1 = lunes … 7 = domingo). */
export const DIAS: { valor: number; nombre: string }[] = [
  { valor: 1, nombre: 'Lunes' },
  { valor: 2, nombre: 'Martes' },
  { valor: 3, nombre: 'Miércoles' },
  { valor: 4, nombre: 'Jueves' },
  { valor: 5, nombre: 'Viernes' },
  { valor: 6, nombre: 'Sábado' },
  { valor: 7, nombre: 'Domingo' },
];

export function nombreDia(valor: number): string {
  return DIAS.find((d) => d.valor === valor)?.nombre ?? '—';
}

/** "08:00" o "08:00:00" → minutos desde medianoche (480). */
export function aMinutos(hora: string): number {
  const [h, m] = hora.split(':').map(Number);
  return h * 60 + m;
}

/**
 * Dos bloques [inicio, fin) se cruzan si comparten al menos un minuto.
 * Tocarse en el borde (08:00–13:00 y 13:00–17:00) no cuenta como cruce.
 * Es la misma regla que aplica el backend con Range de Guava (RN14).
 */
export function seCruzan(
  a: { horaInicio: string; horaFin: string },
  b: { horaInicio: string; horaFin: string },
): boolean {
  return aMinutos(a.horaInicio) < aMinutos(b.horaFin) && aMinutos(b.horaInicio) < aMinutos(a.horaFin);
}

/** Primer bloque del mismo día que choca con el nuevo (sin contar el que se edita). */
export function bloqueQueChoca(
  nuevo: { diaSemana: number; horaInicio: string; horaFin: string },
  existentes: Horario[],
  idEditado: number | null,
): Horario | undefined {
  return existentes.find(
    (h) => h.id !== idEditado && h.diaSemana === nuevo.diaSemana && seCruzan(nuevo, h),
  );
}

/**
 * Validador de grupo (RN13): la hora de fin es posterior a la de inicio y el
 * bloque alcanza para al menos una cita de `duracionMin` minutos.
 */
export function rangoValido(duracionMin: () => number) {
  return (grupo: AbstractControl): ValidationErrors | null => {
    const inicio: string = grupo.get('horaInicio')?.value;
    const fin: string = grupo.get('horaFin')?.value;
    if (!inicio || !fin) {
      return null;
    }
    const minutos = aMinutos(fin) - aMinutos(inicio);
    if (minutos <= 0) {
      return { rangoInvertido: true };
    }
    return minutos < duracionMin() ? { bloqueCorto: true } : null;
  };
}
