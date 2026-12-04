package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.RegistroPacienteDTO;
import com.clinicavitalis.citas.dto.TokenResponseDTO;

/** Autoregistro del paciente en el portal (RF001, CU002). */
public interface RegistroService {

    /**
     * Crea la cuenta del paciente y le inicia sesión.
     *
     * @param solicitud datos personales, correo (será el usuario) y contraseña
     * @param ip        dirección IP del cliente, para la auditoría
     * @return el token JWT de la nueva sesión
     * @throws com.clinicavitalis.citas.exception.ReglaNegocioException
     *         si el correo ya tiene cuenta, el DNI ya tiene cuenta, o el DNI pertenece a un paciente
     *         registrado por recepción con otro correo
     */
    TokenResponseDTO registrar(RegistroPacienteDTO solicitud, String ip);
}
