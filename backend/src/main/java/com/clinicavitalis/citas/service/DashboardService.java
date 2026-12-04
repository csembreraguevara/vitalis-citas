package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.DashboardDTOs.DashboardAdmin;
import com.clinicavitalis.citas.dto.DashboardDTOs.ResumenDia;
import com.clinicavitalis.citas.entity.Rol;

/** Indicadores para la página de inicio de cada rol. */
public interface DashboardService {

    /** Indicadores de gestión del administrador: los mismos que el informe usa para medir los objetivos OE1 a OE5. */
    DashboardAdmin administrador();

    /**
     * Resumen del día. Recepción ve todas las citas; el médico, solo las suyas.
     *
     * @throws com.clinicavitalis.citas.exception.RecursoNoEncontradoException si el médico no tiene ficha asociada
     */
    ResumenDia resumenDelDia(String username, Rol rol);
}
