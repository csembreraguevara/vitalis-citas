import { Cita } from './citas.models';

/** Un día del gráfico de citas (DashboardDTOs.CitasDelDia). */
export interface CitasDelDia {
  fecha: string;
  programadas: number;
  atendidas: number;
  noAsistio: number;
  canceladas: number;
}

export interface OcupacionEspecialidad {
  especialidad: string;
  citas: number;
  turnos: number;
  porcentaje: number;
}

/** GET /api/dashboard/admin: indicadores OE1 a OE5 del informe. */
export interface DashboardAdmin {
  hoy: string;
  citasHoy: number;
  porAtenderHoy: number;
  ocupacionSemana: number;
  tasaInasistencia: number;
  porcentajePortal: number;
  canceladas30: number;
  pacientes: number;
  cuentasPortal: number;
  serie: CitasDelDia[];
  ocupacion: OcupacionEspecialidad[];
  proximasHoy: Cita[];
}

/** GET /api/dashboard/dia: resumen del día para recepción o el médico. */
export interface ResumenDia {
  fecha: string;
  alcance: string;
  total: number;
  atendidas: number;
  porAtender: number;
  noAsistio: number;
  siguiente: Cita | null;
  proximas: Cita[];
}
