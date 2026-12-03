package com.clinicavitalis.citas.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos para crear o modificar una especialidad desde administración (RF005).
 * Los límites coinciden con la tabla {@code especialidad} (nombre único y
 * duración entre 10 y 120 minutos, ck_especialidad_duracion).
 */
public record EspecialidadRequestDTO(
        @NotBlank(message = "ingresa el nombre")
        @Size(max = 60, message = "máximo 60 caracteres") String nombre,
        @Size(max = 250, message = "máximo 250 caracteres") String descripcion,
        @Min(value = 10, message = "la cita dura como mínimo 10 minutos")
        @Max(value = 120, message = "la cita dura como máximo 120 minutos") int duracionCitaMin) {
}
