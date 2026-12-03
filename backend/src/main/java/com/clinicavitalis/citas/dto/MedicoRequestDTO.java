package com.clinicavitalis.citas.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos para registrar o modificar un médico desde administración (RF006).
 * El CMP (Colegio Médico del Perú) es único y se guarda con 6 dígitos.
 */
public record MedicoRequestDTO(
        @NotBlank(message = "ingresa el CMP")
        @Pattern(regexp = "\\d{4,6}", message = "el CMP tiene entre 4 y 6 dígitos") String cmp,
        @NotBlank(message = "ingresa los nombres")
        @Size(max = 80, message = "máximo 80 caracteres") String nombres,
        @NotBlank(message = "ingresa los apellidos")
        @Size(max = 80, message = "máximo 80 caracteres") String apellidos,
        @NotNull(message = "elige la especialidad") Long idEspecialidad,
        @NotBlank(message = "ingresa el consultorio")
        @Size(max = 30, message = "máximo 30 caracteres") String consultorio,
        @Pattern(regexp = "9\\d{8}", message = "el celular tiene 9 dígitos y empieza con 9") String telefono,
        @Email(message = "correo no válido")
        @Size(max = 120, message = "máximo 120 caracteres") String email) {
}
