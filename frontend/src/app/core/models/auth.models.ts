/** Roles del sistema (mismo enum que el backend). */
export type Rol = 'PACIENTE' | 'RECEPCIONISTA' | 'MEDICO' | 'ADMIN';

/** Cuerpo de POST /api/auth/login (LoginRequestDTO). */
export interface LoginRequest {
  username: string;
  password: string;
}

/** Cuerpo de POST /api/auth/registro (RegistroPacienteDTO, RF001). El correo será el usuario. */
export interface RegistroRequest {
  dni: string;
  nombres: string;
  apellidos: string;
  fechaNacimiento: string;
  sexo: 'F' | 'M';
  telefono?: string;
  email: string;
  password: string;
}

/** Respuesta de POST /api/auth/login y /api/auth/registro (TokenResponseDTO). */
export interface TokenResponse {
  token: string;
  tipo: string;
  expiraEnSegundos: number;
  username: string;
  rol: Rol;
}

/** Respuesta de GET /api/auth/me (UsuarioActualDTO). */
export interface UsuarioActual {
  username: string;
  rol: Rol;
}

/** Formato de error que devuelve el GlobalExceptionHandler del backend. */
export interface ErrorResponse {
  status: number;
  error: string;
  mensaje: string;
  detalles: string[];
  fecha: string;
}

/** Sesión guardada en el navegador. */
export interface Sesion {
  token: string;
  username: string;
  rol: Rol;
  expiraEn: number;
}
