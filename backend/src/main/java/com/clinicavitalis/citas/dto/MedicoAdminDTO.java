package com.clinicavitalis.citas.dto;

import com.clinicavitalis.citas.entity.Medico;

/**
 * Médico tal como lo ve el administrador (RF006). A diferencia de {@link MedicoDTO}
 * (catálogo público), sí incluye los datos de contacto y el estado.
 */
public record MedicoAdminDTO(Long id, String cmp, String nombres, String apellidos, String nombreCompleto,
                             Long idEspecialidad, String especialidad, String consultorio,
                             String telefono, String email, boolean activo, boolean tieneCuenta) {

    /** Requiere que la especialidad venga cargada (JOIN FETCH en el repositorio). */
    public static MedicoAdminDTO de(Medico medico) {
        return new MedicoAdminDTO(medico.getId(), medico.getCmp(), medico.getNombres(), medico.getApellidos(),
                medico.getNombreCompleto(), medico.getEspecialidad().getId(),
                medico.getEspecialidad().getNombre(), medico.getConsultorio(), medico.getTelefono(),
                medico.getEmail(), medico.isActivo(), medico.getUsuario() != null);
    }
}
