package com.clinicavitalis.citas.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/** Nueva fecha y hora para una cita confirmada, con el mismo médico (RF011). */
public record ReprogramarCitaRequestDTO(
        @NotNull(message = "elige la nueva fecha") LocalDate fecha,
        @NotNull(message = "elige la nueva hora") LocalTime hora) {
}
