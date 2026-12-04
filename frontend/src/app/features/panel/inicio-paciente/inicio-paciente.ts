import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';

import { ESTADO_CITA, fechaLarga, horaCorta } from '../../../core/formato';
import { mensajeDeError } from '../../../core/http/mensaje-error';
import { Cita } from '../../../core/models/citas.models';
import { CitaService } from '../../../core/services/cita.service';

/** Inicio del paciente: su próxima cita destacada y cuántas tiene pendientes. */
@Component({
  selector: 'app-inicio-paciente',
  imports: [RouterLink],
  templateUrl: './inicio-paciente.html',
  styleUrl: '../panel-comun.scss',
})
export class InicioPaciente implements OnInit {
  private readonly citaService = inject(CitaService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly citas = signal<Cita[] | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly estado = ESTADO_CITA;
  protected readonly fechaLarga = fechaLarga;
  protected readonly horaCorta = horaCorta;

  protected readonly proximas = computed(() =>
    (this.citas() ?? [])
      .filter((c) => (c.estado === 'CONFIRMADA' || c.estado === 'PENDIENTE')
        && new Date(`${c.fecha}T${c.hora.slice(0, 8)}`).getTime() > Date.now())
      .sort((a, b) => (a.fecha + a.hora).localeCompare(b.fecha + b.hora)),
  );
  protected readonly atendidas = computed(() => (this.citas() ?? []).filter((c) => c.estado === 'ATENDIDA').length);

  ngOnInit(): void {
    this.citaService
      .misCitas()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (l) => this.citas.set(l), error: (e) => this.error.set(mensajeDeError(e)) });
  }
}
