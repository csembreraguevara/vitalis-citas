import { FormControl, FormGroup } from '@angular/forms';

import { Horario } from '../../core/models/admin.models';
import { aMinutos, bloqueQueChoca, nombreDia, rangoValido, seCruzan } from './horario';

describe('Reglas del horario semanal (RF007)', () => {
  const manana: Horario = { id: 1, diaSemana: 1, horaInicio: '08:00:00', horaFin: '13:00:00' };

  it('convierte horas a minutos', () => {
    expect(aMinutos('08:30')).toBe(510);
    expect(aMinutos('13:00:00')).toBe(780);
  });

  it('detecta bloques que se cruzan', () => {
    expect(seCruzan({ horaInicio: '12:00', horaFin: '14:00' }, manana)).toBe(true);
    expect(seCruzan({ horaInicio: '09:00', horaFin: '10:00' }, manana)).toBe(true);
  });

  it('acepta bloques que solo se tocan en el borde', () => {
    expect(seCruzan({ horaInicio: '13:00', horaFin: '17:00' }, manana)).toBe(false);
    expect(seCruzan({ horaInicio: '06:00', horaFin: '08:00' }, manana)).toBe(false);
  });

  it('solo compara bloques del mismo día y no choca consigo mismo', () => {
    const martes = { diaSemana: 2, horaInicio: '09:00', horaFin: '12:00' };
    expect(bloqueQueChoca(martes, [manana], null)).toBeUndefined();

    const lunes = { diaSemana: 1, horaInicio: '09:00', horaFin: '12:00' };
    expect(bloqueQueChoca(lunes, [manana], null)).toBe(manana);
    expect(bloqueQueChoca(lunes, [manana], manana.id)).toBeUndefined();
  });

  it('valida que el fin sea posterior y que alcance para una cita', () => {
    const grupo = new FormGroup(
      { horaInicio: new FormControl('10:00'), horaFin: new FormControl('09:00') },
      { validators: rangoValido(() => 30) },
    );
    expect(grupo.hasError('rangoInvertido')).toBe(true);

    grupo.controls.horaFin.setValue('10:20');
    expect(grupo.hasError('bloqueCorto')).toBe(true);

    grupo.controls.horaFin.setValue('12:00');
    expect(grupo.valid).toBe(true);
  });

  it('muestra el nombre del día', () => {
    expect(nombreDia(1)).toBe('Lunes');
    expect(nombreDia(7)).toBe('Domingo');
  });
});
