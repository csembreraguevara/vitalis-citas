import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';

import { fechaLarga, horaCorta } from '../../../core/formato';
import { mensajeDeError } from '../../../core/http/mensaje-error';
import { ResumenDia as Datos } from '../../../core/models/dashboard.models';
import { DashboardService } from '../../../core/services/dashboard.service';

/** Resumen del día para recepción (todas las citas) y para el médico (solo las suyas). */
@Component({
  selector: 'app-resumen-dia',
  imports: [RouterLink],
  templateUrl: './resumen-dia.html',
  styleUrl: '../panel-comun.scss',
})
export class ResumenDia implements OnInit {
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
      .resumenDelDia()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (d) => this.datos.set(d), error: (e) => this.error.set(mensajeDeError(e)) });
  }

  /** Avance del día: citas resueltas (atendidas o no asistió) sobre el total. */
  protected avance(d: Datos): number {
    return d.total ? Math.round((100 * (d.atendidas + d.noAsistio)) / d.total) : 0;
  }
}
