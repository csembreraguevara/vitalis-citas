import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { AdminService } from './admin.service';

describe('AdminService', () => {
  let service: AdminService;
  let http: HttpTestingController;
  const api = `${environment.apiUrl}/admin`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AdminService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('crea una especialidad con POST', () => {
    service
      .crearEspecialidad({ nombre: 'Cardiología', descripcion: null, duracionCitaMin: 30 })
      .subscribe();

    const req = http.expectOne(`${api}/especialidades`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.nombre).toBe('Cardiología');
    req.flush({});
  });

  it('modifica un médico con PUT y lo da de baja con DELETE', () => {
    service
      .actualizarMedico(5, {
        cmp: '072455',
        nombres: 'Rosa',
        apellidos: 'Díaz',
        idEspecialidad: 1,
        consultorio: 'C-301',
        telefono: null,
        email: null,
      })
      .subscribe();
    expect(http.expectOne(`${api}/medicos/5`).request.method).toBe('PUT');

    service.bajaMedico(5).subscribe();
    expect(http.expectOne(`${api}/medicos/5`).request.method).toBe('DELETE');
  });

  it('filtra médicos por especialidad solo si se indica', () => {
    service.medicos(2).subscribe();
    expect(http.expectOne(`${api}/medicos?especialidadId=2`).request.method).toBe('GET');

    service.medicos().subscribe();
    expect(http.expectOne(`${api}/medicos`).request.params.has('especialidadId')).toBe(false);
  });

  it('reactiva con PATCH y quita un bloque de horario con DELETE', () => {
    service.reactivarEspecialidad(3).subscribe();
    expect(http.expectOne(`${api}/especialidades/3/reactivar`).request.method).toBe('PATCH');

    service.quitarHorario(11).subscribe();
    expect(http.expectOne(`${api}/horarios/11`).request.method).toBe('DELETE');
  });

  it('RF003: crea una cuenta del personal y la desbloquea', () => {
    service.crearUsuario({ username: 'recepcion02', password: 'Clave2026', rol: 'RECEPCIONISTA', idMedico: null }).subscribe();
    const crear = http.expectOne(`${api}/usuarios`);
    expect(crear.request.method).toBe('POST');
    expect(crear.request.body.rol).toBe('RECEPCIONISTA');
    crear.flush({ id: 9 });

    service.cambiarEstadoUsuario(9, 'desbloquear').subscribe();
    const desbloquear = http.expectOne(`${api}/usuarios/9/desbloquear`);
    expect(desbloquear.request.method).toBe('PATCH');
    desbloquear.flush({ id: 9 });
  });
});
