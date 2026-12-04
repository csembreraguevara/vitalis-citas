package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.entity.Cita;

/**
 * Programa los avisos al paciente sobre su cita (RF014, RF015).
 * Solo los deja registrados en la tabla {@code notificacion}; los envía {@code NotificacionScheduler}.
 */
public interface NotificacionService {

    /** Cita confirmada: aviso de confirmación inmediato y recordatorio 24 horas antes. */
    void programarConfirmacion(Cita cita);

    /** Cita reprogramada: aviso del cambio y nuevo recordatorio (se anula el anterior). */
    void programarReprogramacion(Cita cita);

    /** Cita cancelada: aviso de cancelación y se anula el recordatorio pendiente. */
    void programarCancelacion(Cita cita);
}
