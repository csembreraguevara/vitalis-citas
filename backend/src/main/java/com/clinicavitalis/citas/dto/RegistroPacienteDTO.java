package com.clinicavitalis.citas.dto;

import com.clinicavitalis.citas.entity.Sexo;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Datos con los que un paciente crea su propia cuenta en el portal (RF001, CU002).
 * El correo será su usuario. La contraseña llega en texto plano por HTTPS y solo se guarda su hash BCrypt.
 */
public record RegistroPacienteDTO(
        @NotBlank(message = "ingresa el DNI")
        @Pattern(regexp = "\\d{8}", message = "el DNI tiene 8 dígitos") String dni,
        @NotBlank(message = "ingresa los nombres")
        @Size(max = 80, message = "máximo 80 caracteres") String nombres,
        @NotBlank(message = "ingresa los apellidos")
        @Size(max = 80, message = "máximo 80 caracteres") String apellidos,
        @NotNull(message = "ingresa la fecha de nacimiento")
        @Past(message = "la fecha de nacimiento debe ser pasada") LocalDate fechaNacimiento,
        @NotNull(message = "elige el sexo") Sexo sexo,
        @Pattern(regexp = "9\\d{8}", message = "el celular tiene 9 dígitos y empieza con 9") String telefono,
        @NotBlank(message = "ingresa el correo")
        @Email(message = "correo no válido")
        @Size(max = 100, message = "máximo 100 caracteres") String email,
        @NotBlank(message = "ingresa la contraseña")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
                message = "la contraseña tiene al menos 8 caracteres, con letras y números") String password) {

    /** Evita que la contraseña aparezca en los logs si alguien imprime el objeto. */
    @Override
    public String toString() {
        return "RegistroPacienteDTO[dni=" + dni + ", email=" + email + ", password=****]";
    }
}
