package com.clinicavitalis.citas.facade;

import com.clinicavitalis.citas.dto.CitaDTO;
import com.clinicavitalis.citas.dto.CitaRequestDTO;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.exception.RecursoNoEncontradoException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.service.CitaService;
import com.clinicavitalis.citas.service.NotificacionService;
import com.clinicavitalis.citas.service.impl.RegistroAuditoria;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Patrón Facade: una sola operación para el controlador, que por dentro coordina tres servicios
 * en la misma transacción (si uno falla, se revierte todo):
 * <ol>
 *   <li>{@link CitaService} aplica las reglas de la cita (RN01 a RN06).</li>
 *   <li>{@link NotificacionService} programa los avisos al paciente (RF014, RF015).</li>
 *   <li>{@link RegistroAuditoria} deja constancia de quién hizo qué (RF018).</li>
 * </ol>
 */
@Component
public class ReservaFacade {

    private final CitaService citaService;
    private final NotificacionService notificacionService;
    private final RegistroAuditoria auditoria;
    private final CitaRepository citaRepository;

    public ReservaFacade(CitaService citaService, NotificacionService notificacionService,
                         RegistroAuditoria auditoria, CitaRepository citaRepository) {
        this.citaService = citaService;
        this.notificacionService = notificacionService;
        this.auditoria = auditoria;
        this.citaRepository = citaRepository;
    }

    /** La reserva de recepción queda confirmada al instante y genera sus avisos; la del paciente espera su confirmación. */
    @Transactional
    public CitaDTO reservar(CitaRequestDTO solicitud, String username, Rol rol) {
        CitaDTO cita = citaService.reservar(solicitud, username, rol);
        if ("CONFIRMADA".equals(cita.estado())) {
            notificacionService.programarConfirmacion(entidad(cita));
        }
        auditoria.registrar(username, "RESERVAR_CITA", "cita", cita.id(),
                "Cita " + cita.fecha() + " " + cita.hora() + " con " + cita.medico() + " (" + cita.estado() + ")");
        return cita;
    }

    @Transactional(noRollbackFor = com.clinicavitalis.citas.exception.ReglaNegocioException.class)
    public CitaDTO confirmar(Long idCita, String username) {
        CitaDTO cita = citaService.confirmar(idCita, username);
        notificacionService.programarConfirmacion(entidad(cita));
        auditoria.registrar(username, "CONFIRMAR_CITA", "cita", idCita, "Reserva confirmada por el paciente");
        return cita;
    }

    @Transactional
    public CitaDTO reprogramar(Long idCita, LocalDate fecha, LocalTime hora, String username, Rol rol) {
        CitaDTO cita = citaService.reprogramar(idCita, fecha, hora, username, rol);
        notificacionService.programarReprogramacion(entidad(cita));
        auditoria.registrar(username, "REPROGRAMAR_CITA", "cita", idCita, "Nueva fecha " + fecha + " " + hora);
        return cita;
    }

    @Transactional
    public CitaDTO cancelar(Long idCita, String motivo, String username, Rol rol) {
        CitaDTO cita = citaService.cancelar(idCita, motivo, username, rol);
        notificacionService.programarCancelacion(entidad(cita));
        auditoria.registrar(username, "CANCELAR_CITA", "cita", idCita, "Motivo: " + motivo);
        return cita;
    }

    private Cita entidad(CitaDTO cita) {
        return citaRepository.buscarDetalle(cita.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Cita no encontrada"));
    }
}
