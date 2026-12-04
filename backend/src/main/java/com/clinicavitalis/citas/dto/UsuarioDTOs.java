package com.clinicavitalis.citas.dto;

import com.clinicavitalis.citas.entity.Rol;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** DTO del mantenimiento de usuarios (administración de cuentas). */
public final class UsuarioDTOs {

    private UsuarioDTOs() {
    }

    /**
     * Cuenta vista por el administrador. Nunca incluye el hash de la contraseña.
     *
     * @param vinculo nombre del médico o del paciente dueño de la cuenta, si lo hay
     */
    public record UsuarioAdmin(Long id, String username, Rol rol, boolean activo, boolean bloqueado,
                               LocalDateTime ultimoAcceso, String vinculo) {
    }

    /** Alta de una cuenta del personal. Los pacientes crean la suya en el portal (RF001). */
    public record NuevoUsuario(
            @NotBlank(message = "ingresa el usuario")
            @Size(min = 4, max = 100, message = "entre 4 y 100 caracteres")
            @Pattern(regexp = "[A-Za-z0-9._@-]+", message = "solo letras, números, punto, guion y arroba") String username,
            @NotBlank(message = "ingresa la contraseña")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
                    message = "la contraseña tiene al menos 8 caracteres, con letras y números") String password,
            @NotNull(message = "elige el rol") Rol rol,
            Long idMedico) {

        @Override
        public String toString() {
            return "NuevoUsuario[username=" + username + ", rol=" + rol + ", password=****]";
        }
    }

    /** Nueva contraseña asignada por el administrador. */
    public record NuevaClave(
            @NotBlank(message = "ingresa la contraseña")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
                    message = "la contraseña tiene al menos 8 caracteres, con letras y números") String password) {

        @Override
        public String toString() {
            return "NuevaClave[****]";
        }
    }
}
