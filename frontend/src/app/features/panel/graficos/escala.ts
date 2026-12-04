import { CitasDelDia } from '../../../core/models/dashboard.models';

/** Total de citas de un día que se dibuja en el gráfico. */
export function totalDelDia(d: CitasDelDia): number {
  return d.programadas + d.atendidas + d.noAsistio + d.canceladas;
}

/**
 * Máximo "redondo" del eje Y para que las marcas sean legibles: 0, 5, 10, 20, 25, 50...
 * Siempre es mayor o igual al valor más alto de la serie.
 */
export function maximoEje(valores: number[]): number {
  const mayor = Math.max(0, ...valores);
  if (mayor === 0) {
    return 5;
  }
  const potencia = 10 ** Math.floor(Math.log10(mayor));
  for (const paso of [1, 2, 2.5, 5, 10]) {
    if (paso * potencia >= mayor) {
      return paso * potencia;
    }
  }
  return 10 * potencia;
}

/** Segmentos apilados de una columna, de abajo hacia arriba, ya escalados a la altura del gráfico. */
export function segmentos(d: CitasDelDia, alto: number, maximo: number) {
  const capas = [
    { clave: 'atendidas', valor: d.atendidas },
    { clave: 'noAsistio', valor: d.noAsistio },
    { clave: 'programadas', valor: d.programadas },
    { clave: 'canceladas', valor: d.canceladas },
  ] as const;
  let base = alto;
  return capas
    .filter((c) => c.valor > 0)
    .map((c) => {
      const h = (c.valor / maximo) * alto;
      base -= h;
      return { clave: c.clave, valor: c.valor, y: base, h };
    });
}
