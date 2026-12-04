import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { CitaService } from './cita.service';

describe('CitaService', () => {
  let service: CitaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(CitaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('RF011: reprograma con PATCH enviando la nueva fecha y hora', () => {
    let fechaNueva = '';
    service.reprogramar(7, '2026-12-11', '10:00:00').subscribe((cita) => (fechaNueva = cita.fecha));

    const req = http.expectOne(`${environment.apiUrl}/citas/7/reprogramar`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ fecha: '2026-12-11', hora: '10:00:00' });
    req.flush({ id: 7, fecha: '2026-12-11', hora: '10:00:00', estado: 'CONFIRMADA' });

    expect(fechaNueva).toBe('2026-12-11');
  });

  it('cancela con PATCH enviando el motivo', () => {
    service.cancelar(7, 'viaje').subscribe();
    const req = http.expectOne(`${environment.apiUrl}/citas/7/cancelar`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ motivo: 'viaje' });
    req.flush({});
  });
});
