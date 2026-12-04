import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { DashboardService } from './dashboard.service';

describe('DashboardService', () => {
  let service: DashboardService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(DashboardService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('pide los indicadores del administrador', () => {
    let ocupacion = -1;
    service.administrador().subscribe((d) => (ocupacion = d.ocupacionSemana));
    const req = http.expectOne(`${environment.apiUrl}/dashboard/admin`);
    expect(req.request.method).toBe('GET');
    req.flush({ ocupacionSemana: 42.5, serie: [], ocupacion: [], proximasHoy: [] });
    expect(ocupacion).toBe(42.5);
  });

  it('pide el resumen del día de recepción o del médico', () => {
    service.resumenDelDia().subscribe();
    const req = http.expectOne(`${environment.apiUrl}/dashboard/dia`);
    expect(req.request.method).toBe('GET');
    req.flush({ total: 0, proximas: [] });
  });
});
