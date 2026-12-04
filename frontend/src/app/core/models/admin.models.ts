/** Modelos del mantenimiento de administración (mismos nombres que los DTO del backend). */

/** EspecialidadAdminDTO (RF005). */
export interface EspecialidadAdmin {
  id: number;
  nombre: string;
  descripcion: string | null;
  duracionCitaMin: number;
  activo: boolean;
  medicosActivos: number;
}

/** Cuerpo de POST/PUT /api/admin/especialidades. */
export interface EspecialidadRequest {
  nombre: string;
  descripcion: string | null;
  duracionCitaMin: number;
}

/** MedicoAdminDTO (RF006). */
export interface MedicoAdmin {
  id: number;
  cmp: string;
  nombres: string;
  apellidos: string;
  nombreCompleto: string;
  idEspecialidad: number;
  especialidad: string;
  consultorio: string;
  telefono: string | null;
  email: string | null;
  activo: boolean;
  tieneCuenta: boolean;
}

/** Cuerpo de POST/PUT /api/admin/medicos. */
export interface MedicoRequest {
  cmp: string;
  nombres: string;
  apellidos: string;
  idEspecialidad: number;
  consultorio: string;
  telefono: string | null;
  email: string | null;
}

/** HorarioDTO (RF007). Día: 1 = lunes … 7 = domingo. Horas "HH:mm:ss". */
export interface Horario {
  id: number;
  diaSemana: number;
  horaInicio: string;
  horaFin: string;
}

/** Cuerpo de POST /api/admin/medicos/{id}/horarios y PUT /api/admin/horarios/{id}. */
export interface HorarioRequest {
  diaSemana: number;
  horaInicio: string;
  horaFin: string;
}

/** UsuarioDTOs.UsuarioAdmin: cuenta vista por el administrador (sin contraseña). */
export interface UsuarioAdmin {
  id: number;
  username: string;
  rol: 'PACIENTE' | 'RECEPCIONISTA' | 'MEDICO' | 'ADMIN';
  activo: boolean;
  bloqueado: boolean;
  ultimoAcceso: string | null;
  vinculo: string | null;
}

/** Cuerpo de POST /api/admin/usuarios. Los pacientes no se crean aquí. */
export interface UsuarioRequest {
  username: string;
  password: string;
  rol: 'RECEPCIONISTA' | 'MEDICO' | 'ADMIN';
  idMedico: number | null;
}
