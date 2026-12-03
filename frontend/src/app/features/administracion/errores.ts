import { HttpErrorResponse } from '@angular/common/http';

import { mensajeDeError } from '../../core/http/mensaje-error';
import { ErrorResponse } from '../../core/models/auth.models';

/** Mensaje principal y lista de campos inválidos (400 de Bean Validation). */
export interface ErrorFormulario {
  mensaje: string;
  detalles: string[];
}

export function errorFormulario(error: unknown): ErrorFormulario {
  const detalles =
    error instanceof HttpErrorResponse
      ? ((error.error as Partial<ErrorResponse> | null)?.detalles ?? [])
      : [];
  return { mensaje: mensajeDeError(error), detalles };
}
