package com.clinicavitalis.citas.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

/**
 * Bloque semanal de atención de un médico (RF007).
 * Día: 1 = lunes … 7 = domingo (ISO-8601, igual que la tabla {@code horario_medico}).
 */
public record HorarioRequestDTO(
        @NotNull(message = "elige el día")
        @Min(value = 1, message = "el día va de 1 (lunes) a 7 (domingo)")
        @Max(value = 7, message = "el día va de 1 (lunes) a 7 (domingo)") Integer diaSemana,
        @NotNull(message = "ingresa la hora de inicio") LocalTime horaInicio,
        @NotNull(message = "ingresa la hora de fin") LocalTime horaFin) {
}
