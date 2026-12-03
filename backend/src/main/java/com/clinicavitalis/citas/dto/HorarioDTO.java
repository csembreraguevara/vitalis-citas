package com.clinicavitalis.citas.dto;

import com.clinicavitalis.citas.entity.HorarioMedico;

import java.time.LocalTime;

/** Bloque de atención semanal de un médico (RF007). */
public record HorarioDTO(Long id, int diaSemana, LocalTime horaInicio, LocalTime horaFin) {

    public static HorarioDTO de(HorarioMedico horario) {
        return new HorarioDTO(horario.getId(), horario.getDiaSemana(), horario.getHoraInicio(),
                horario.getHoraFin());
    }
}
