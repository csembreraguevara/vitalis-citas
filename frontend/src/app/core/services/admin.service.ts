import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  EspecialidadAdmin,
  EspecialidadRequest,
  Horario,
  HorarioRequest,
  MedicoAdmin,
  MedicoRequest,
  UsuarioAdmin,
  UsuarioRequest,
} from '../models/admin.models';

/**
 * Mantenimiento de especialidades, médicos y horarios (RF005, RF006, RF007).
 * Solo el rol ADMIN puede usar /api/admin: cualquier otro recibe 403.
 *
 * Métodos HTTP: GET consulta, POST crea, PUT modifica, DELETE da de baja
 * (baja lógica en especialidades y médicos) y PATCH reactiva.
 */
@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.apiUrl}/admin`;

  // ---------- Especialidades ----------

  especialidades(): Observable<EspecialidadAdmin[]> {
    return this.http.get<EspecialidadAdmin[]>(`${this.api}/especialidades`);
  }

  crearEspecialidad(datos: EspecialidadRequest): Observable<EspecialidadAdmin> {
    return this.http.post<EspecialidadAdmin>(`${this.api}/especialidades`, datos);
  }

  actualizarEspecialidad(id: number, datos: EspecialidadRequest): Observable<EspecialidadAdmin> {
    return this.http.put<EspecialidadAdmin>(`${this.api}/especialidades/${id}`, datos);
  }

  bajaEspecialidad(id: number): Observable<EspecialidadAdmin> {
    return this.http.delete<EspecialidadAdmin>(`${this.api}/especialidades/${id}`);
  }

  reactivarEspecialidad(id: number): Observable<EspecialidadAdmin> {
    return this.http.patch<EspecialidadAdmin>(`${this.api}/especialidades/${id}/reactivar`, {});
  }

  // ---------- Médicos ----------

  medicos(idEspecialidad: number | null = null): Observable<MedicoAdmin[]> {
    const params = idEspecialidad
      ? new HttpParams().set('especialidadId', idEspecialidad)
      : new HttpParams();
    return this.http.get<MedicoAdmin[]>(`${this.api}/medicos`, { params });
  }

  crearMedico(datos: MedicoRequest): Observable<MedicoAdmin> {
    return this.http.post<MedicoAdmin>(`${this.api}/medicos`, datos);
  }

  actualizarMedico(id: number, datos: MedicoRequest): Observable<MedicoAdmin> {
    return this.http.put<MedicoAdmin>(`${this.api}/medicos/${id}`, datos);
  }

  bajaMedico(id: number): Observable<MedicoAdmin> {
    return this.http.delete<MedicoAdmin>(`${this.api}/medicos/${id}`);
  }

  reactivarMedico(id: number): Observable<MedicoAdmin> {
    return this.http.patch<MedicoAdmin>(`${this.api}/medicos/${id}/reactivar`, {});
  }

  // ---------- Horarios ----------

  horarios(idMedico: number): Observable<Horario[]> {
    return this.http.get<Horario[]>(`${this.api}/medicos/${idMedico}/horarios`);
  }

  agregarHorario(idMedico: number, datos: HorarioRequest): Observable<Horario> {
    return this.http.post<Horario>(`${this.api}/medicos/${idMedico}/horarios`, datos);
  }

  actualizarHorario(idHorario: number, datos: HorarioRequest): Observable<Horario> {
    return this.http.put<Horario>(`${this.api}/horarios/${idHorario}`, datos);
  }

  quitarHorario(idHorario: number): Observable<void> {
    return this.http.delete<void>(`${this.api}/horarios/${idHorario}`);
  }

  // ---------- Usuarios ----------

  usuarios(): Observable<UsuarioAdmin[]> {
    return this.http.get<UsuarioAdmin[]>(`${this.api}/usuarios`);
  }

  crearUsuario(datos: UsuarioRequest): Observable<UsuarioAdmin> {
    return this.http.post<UsuarioAdmin>(`${this.api}/usuarios`, datos);
  }

  /** accion: activar, desactivar o desbloquear. */
  cambiarEstadoUsuario(id: number, accion: 'activar' | 'desactivar' | 'desbloquear'): Observable<UsuarioAdmin> {
    return this.http.patch<UsuarioAdmin>(`${this.api}/usuarios/${id}/${accion}`, {});
  }

  cambiarClave(id: number, password: string): Observable<UsuarioAdmin> {
    return this.http.put<UsuarioAdmin>(`${this.api}/usuarios/${id}/clave`, { password });
  }
}
