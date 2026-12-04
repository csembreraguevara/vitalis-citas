import { maximoEje, segmentos, totalDelDia } from './escala';

describe('Escala del gráfico de citas', () => {
  const dia = { fecha: '2026-12-01', programadas: 2, atendidas: 6, noAsistio: 1, canceladas: 1 };

  it('suma todas las capas del día', () => {
    expect(totalDelDia(dia)).toBe(10);
  });

  it('elige un máximo redondo mayor o igual al valor más alto', () => {
    expect(maximoEje([0, 0])).toBe(5);
    expect(maximoEje([7, 3])).toBe(10);
    expect(maximoEje([18])).toBe(20);
    expect(maximoEje([23])).toBe(25);
    expect(maximoEje([41])).toBe(50);
  });

  it('apila las capas de abajo hacia arriba sin pasar la altura', () => {
    const capas = segmentos(dia, 100, 10);
    expect(capas.map((c) => c.clave)).toEqual(['atendidas', 'noAsistio', 'programadas', 'canceladas']);
    expect(capas[0].y).toBe(40);
    expect(capas.reduce((s, c) => s + c.h, 0)).toBe(100);
    expect(segmentos({ ...dia, noAsistio: 0 }, 100, 10).some((c) => c.clave === 'noAsistio')).toBe(false);
  });
});
