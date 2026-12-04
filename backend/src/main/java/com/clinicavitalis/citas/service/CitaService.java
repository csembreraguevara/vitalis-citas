package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.CitaDTO;
import com.clinicavitalis.citas.dto.CitaRequestDTO;
import com.clinicavitalis.citas.entity.Rol;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Reserva, confirmación, reprogramación, cancelación y consulta de citas (RF009–RF012). */
public interface CitaService {

    CitaDTO reservar(CitaRequestDTO solicitud, String username, Rol rol);

    CitaDTO confirmar(Long idCita, String username);

    CitaDTO cancelar(Long idCita, String motivo, String username, Rol rol);

    /**
     * Cambia la fecha y hora de una cita confirmada, con el mismo médico (RF011).
     *
     * @throws org.springframework.security.access.AccessDeniedException si el paciente no es el dueño de la cita
     * @throws com.clinicavitalis.citas.exception.ReglaNegocioException si faltan menos de 2 horas, la cita no
     *         está confirmada o el turno nuevo no es válido
     * @throws com.clinicavitalis.citas.exception.HorarioOcupadoException si el turno nuevo ya está ocupado
     */
    CitaDTO reprogramar(Long idCita, LocalDate nuevaFecha, LocalTime nuevaHora, String username, Rol rol);

    List<CitaDTO> misCitas(String username);
}
