package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.MedicoAdminDTO;
import com.clinicavitalis.citas.dto.MedicoRequestDTO;

import java.util.List;

/**
 * Mantenimiento de médicos por el administrador (RF006).
 * La baja es lógica para conservar el historial de citas del médico.
 */
public interface MedicoAdminService {

    /** Con {@code idEspecialidad} null devuelve todos, activos e inactivos. */
    List<MedicoAdminDTO> listar(Long idEspecialidad);

    MedicoAdminDTO obtener(Long id);

    MedicoAdminDTO crear(MedicoRequestDTO solicitud, String usuario);

    MedicoAdminDTO actualizar(Long id, MedicoRequestDTO solicitud, String usuario);

    /** No se permite si el médico tiene citas futuras pendientes o confirmadas. */
    MedicoAdminDTO darDeBaja(Long id, String usuario);

    MedicoAdminDTO reactivar(Long id, String usuario);
}
