import { FormControl, FormGroup } from '@angular/forms';

import { claveSegura, clavesIguales, noFutura } from './validadores-cuenta';

describe('Validadores de la cuenta del paciente (RF001)', () => {
  it('RN18: exige 8 caracteres con letras y números', () => {
    expect(claveSegura(new FormControl('Clave2026'))).toBeNull();
    expect(claveSegura(new FormControl('corta1'))).toEqual({ claveDebil: true });
    expect(claveSegura(new FormControl('soloLetras'))).toEqual({ claveDebil: true });
    expect(claveSegura(new FormControl('12345678'))).toEqual({ claveDebil: true });
    expect(claveSegura(new FormControl(''))).toBeNull();
  });

  it('la confirmación debe coincidir con la contraseña', () => {
    const grupo = new FormGroup({
      password: new FormControl('Clave2026'),
      confirmacion: new FormControl('Clave2025'),
    });
    expect(clavesIguales(grupo)).toEqual({ clavesDistintas: true });
    grupo.controls.confirmacion.setValue('Clave2026');
    expect(clavesIguales(grupo)).toBeNull();
  });

  it('la fecha de nacimiento no puede ser futura', () => {
    expect(noFutura(new FormControl('1994-02-18'))).toBeNull();
    expect(noFutura(new FormControl('2999-01-01'))).toEqual({ futura: true });
  });
});
