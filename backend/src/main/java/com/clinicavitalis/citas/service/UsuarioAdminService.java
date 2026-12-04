package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.UsuarioDTOs.NuevoUsuario;
import com.clinicavitalis.citas.dto.UsuarioDTOs.UsuarioAdmin;

import java.util.List;

/** Mantenimiento de cuentas de acceso por el administrador (RF003). */
public interface UsuarioAdminService {

    List<UsuarioAdmin> listar();

    /** Crea la cuenta de un recepcionista, médico o administrador. */
    UsuarioAdmin crear(NuevoUsuario solicitud, String admin);

    UsuarioAdmin activar(Long id, String admin);

    UsuarioAdmin desactivar(Long id, String admin);

    UsuarioAdmin desbloquear(Long id, String admin);

    UsuarioAdmin cambiarClave(Long id, String nuevaClave, String admin);
}
