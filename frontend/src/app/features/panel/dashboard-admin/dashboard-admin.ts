import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { fechaLarga, horaCorta } from '../../../core/formato';
import { mensajeDeError } from '../../../core/http/mensaje-error';
import { DashboardAdmin as Datos } from '../../../core/models/dashboard.models';
import { DashboardService } from '../../../core/services/dashboard.service';
import { GraficoCitas } from '../graficos/grafico-citas';

/**
 * Dashboard del administrador: los indicadores con los que el informe mide los objetivos
 * (OE1 canal digital, OE4 inasistencia) más la ocupación de la semana y la agenda de hoy.
 */
@Component({
  selector: 'app-dashboard-admin',
  imports: [GraficoCitas, DecimalPipe, RouterLink],
  templateUrl: './dashboard-admin.html',
  styleUrl: '../panel-comun.scss',
})
export class DashboardAdmin implements OnInit {
  private readonly dashboard = inject(DashboardService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly datos = signal<Datos | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly fechaLarga = fechaLarga;
  protected readonly horaCorta = horaCorta;

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.error.set(null);
    this.dashboard
      .administrador()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (d) => this.datos.set(d),
        error: (e) => this.error.set(mensajeDeError(e)),
      });
  }

  /** Meta del informe (tabla de indicadores): inasistencia ≤ 10 %, canal digital ≥ 40 %. */
  protected cumple(valor: number, meta: number, mayorEsMejor: boolean): boolean {
    return mayorEsMejor ? valor >= meta : valor <= meta;
  }
}
