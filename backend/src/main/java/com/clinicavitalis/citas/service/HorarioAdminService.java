package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.HorarioDTO;
import com.clinicavitalis.citas.dto.HorarioRequestDTO;

import java.util.List;

/**
 * Horario semanal de atención de cada médico (RF007). La disponibilidad de
 * turnos (RF008) se calcula a partir de estos bloques.
 */
public interface HorarioAdminService {

    List<HorarioDTO> listar(Long idMedico);

    HorarioDTO crear(Long idMedico, HorarioRequestDTO solicitud, String usuario);

    HorarioDTO actualizar(Long idHorario, HorarioRequestDTO solicitud, String usuario);

    /** No se permite si dentro del bloque hay citas futuras pendientes o confirmadas. */
    void eliminar(Long idHorario, String usuario);
}
