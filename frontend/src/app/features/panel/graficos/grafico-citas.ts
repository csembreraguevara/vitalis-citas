import { Component, computed, input } from '@angular/core';

import { CitasDelDia } from '../../../core/models/dashboard.models';
import { maximoEje, segmentos, totalDelDia } from './escala';

const ALTO = 180;
const ARRIBA = 14; // espacio para que la marca superior del eje no se corte
const ANCHO_COLUMNA = 18;
const SEPARACION = 6;
const MARGEN_IZQ = 34;

/**
 * Columnas apiladas de citas por día, dibujadas en SVG sin librerías externas.
 * Recibe la serie con input() y marca el día de hoy; cada columna muestra su detalle al pasar el puntero.
 */
@Component({
  selector: 'app-grafico-citas',
  template: `
    <figure class="mb-0">
      <svg [attr.viewBox]="'0 -' + arriba + ' ' + ancho() + ' ' + (alto + 40 + arriba)" class="w-100" role="img"
           [attr.aria-label]="'Citas por día del ' + serie()[0]?.fecha + ' al ' + serie()[serie().length - 1]?.fecha">
        @for (marca of marcas(); track marca) {
          <line [attr.x1]="margen" [attr.x2]="ancho()" [attr.y1]="y(marca)" [attr.y2]="y(marca)" class="rejilla" />
          <text [attr.x]="margen - 6" [attr.y]="y(marca) + 4" class="eje" text-anchor="end">{{ marca }}</text>
        }
        @for (dia of serie(); track dia.fecha; let i = $index) {
          <g>
            <title>{{ etiqueta(dia) }}</title>
            @if (dia.fecha === hoy()) {
              <rect [attr.x]="x(i) - 3" y="0" [attr.width]="columna + 6" [attr.height]="alto" class="hoy" rx="3" />
            }
            @for (s of capas(dia); track s.clave) {
              <rect [attr.x]="x(i)" [attr.y]="s.y" [attr.width]="columna" [attr.height]="s.h" [attr.class]="s.clave" />
            }
            @if (rotular(i)) {
              <text [attr.x]="x(i) + columna / 2" [attr.y]="alto + 22" class="eje" [class.eje--hoy]="dia.fecha === hoy()"
                    text-anchor="middle">{{ dia.fecha === hoy() ? 'Hoy' : dia.fecha.slice(8) + '/' + dia.fecha.slice(5, 7) }}</text>
            }
          </g>
        }
      </svg>
      <figcaption class="leyenda">
        <span><i class="atendidas"></i>Atendidas</span>
        <span><i class="noAsistio"></i>No asistió</span>
        <span><i class="programadas"></i>Programadas</span>
        <span><i class="canceladas"></i>Canceladas</span>
      </figcaption>
    </figure>
  `,
  styles: `
    .rejilla { stroke: #e3e8ea; stroke-width: 1; }
    .eje { font-size: 15px; fill: #6b7280; }
    .eje--hoy { fill: var(--vitalis-primario); font-weight: 700; }
    .hoy { fill: rgb(15 118 110 / 8%); }
    .atendidas { fill: var(--vitalis-primario); }
    .noAsistio { fill: #d97706; }
    .programadas { fill: #5eead4; }
    .canceladas { fill: #cbd5e1; }
    .leyenda { display: flex; flex-wrap: wrap; gap: 0.25rem 1rem; font-size: 0.8rem; color: #4b5563; margin-top: 0.25rem; }
    .leyenda i { display: inline-block; width: 0.7rem; height: 0.7rem; border-radius: 2px; margin-right: 0.35rem; vertical-align: -1px; }
    .leyenda i.atendidas { background: var(--vitalis-primario); }
    .leyenda i.noAsistio { background: #d97706; }
    .leyenda i.programadas { background: #5eead4; }
    .leyenda i.canceladas { background: #cbd5e1; }
  `,
})
export class GraficoCitas {
  readonly serie = input.required<CitasDelDia[]>();
  readonly hoy = input<string>('');

  protected readonly alto = ALTO;
  protected readonly columna = ANCHO_COLUMNA;
  protected readonly margen = MARGEN_IZQ;
  protected readonly arriba = ARRIBA;

  protected readonly maximo = computed(() => maximoEje(this.serie().map(totalDelDia)));
  protected readonly marcas = computed(() => [0, 0.5, 1].map((f) => Math.round(this.maximo() * f)));
  protected readonly ancho = computed(() => MARGEN_IZQ + this.serie().length * (ANCHO_COLUMNA + SEPARACION));

  protected x(i: number): number {
    return MARGEN_IZQ + SEPARACION / 2 + i * (ANCHO_COLUMNA + SEPARACION);
  }

  /** Se rotula cada 7 días y el día de hoy, sin poner etiquetas pegadas a la de hoy. */
  protected rotular(i: number): boolean {
    const indiceHoy = this.serie().findIndex((d) => d.fecha === this.hoy());
    if (i === indiceHoy) {
      return true;
    }
    return i % 7 === 0 && (indiceHoy < 0 || Math.abs(i - indiceHoy) > 2);
  }

  protected y(valor: number): number {
    return ALTO - (valor / this.maximo()) * ALTO;
  }

  protected capas(dia: CitasDelDia) {
    return segmentos(dia, ALTO, this.maximo());
  }

  protected etiqueta(d: CitasDelDia): string {
    return `${d.fecha}: ${d.atendidas} atendidas, ${d.noAsistio} no asistió, ${d.programadas} programadas, ${d.canceladas} canceladas`;
  }
}
