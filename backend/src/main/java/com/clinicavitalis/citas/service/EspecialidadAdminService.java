package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.EspecialidadAdminDTO;
import com.clinicavitalis.citas.dto.EspecialidadRequestDTO;

import java.util.List;

/**
 * Mantenimiento de especialidades por el administrador (RF005).
 * La baja es lógica: la especialidad deja de verse en el catálogo pero
 * sus citas antiguas siguen apuntando a ella.
 */
public interface EspecialidadAdminService {

    List<EspecialidadAdminDTO> listar();

    EspecialidadAdminDTO crear(EspecialidadRequestDTO solicitud, String usuario);

    EspecialidadAdminDTO actualizar(Long id, EspecialidadRequestDTO solicitud, String usuario);

    /** No se permite si todavía tiene médicos activos. */
    EspecialidadAdminDTO darDeBaja(Long id, String usuario);

    EspecialidadAdminDTO reactivar(Long id, String usuario);
}
