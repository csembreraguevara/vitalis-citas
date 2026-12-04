import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { DashboardAdmin, ResumenDia } from '../models/dashboard.models';

/** Indicadores de la página de inicio según el rol. */
@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.apiUrl}/dashboard`;

  administrador(): Observable<DashboardAdmin> {
    return this.http.get<DashboardAdmin>(`${this.api}/admin`);
  }

  resumenDelDia(): Observable<ResumenDia> {
    return this.http.get<ResumenDia>(`${this.api}/dia`);
  }
}
