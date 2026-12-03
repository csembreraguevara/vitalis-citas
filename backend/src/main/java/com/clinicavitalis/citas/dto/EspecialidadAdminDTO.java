package com.clinicavitalis.citas.dto;

import com.clinicavitalis.citas.entity.Especialidad;

/**
 * Especialidad tal como la ve el administrador (RF005): incluye las inactivas
 * y cuántos médicos activos tiene, para saber si se puede dar de baja.
 */
public record EspecialidadAdminDTO(Long id, String nombre, String descripcion, int duracionCitaMin,
                                   boolean activo, long medicosActivos) {

    public static EspecialidadAdminDTO de(Especialidad especialidad, long medicosActivos) {
        return new EspecialidadAdminDTO(especialidad.getId(), especialidad.getNombre(),
                especialidad.getDescripcion(), especialidad.getDuracionCitaMin(),
                especialidad.isActivo(), medicosActivos);
    }
}
