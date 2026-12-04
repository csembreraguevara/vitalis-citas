package com.clinicavitalis.citas.scheduler;

import com.clinicavitalis.citas.entity.EstadoNotificacion;
import com.clinicavitalis.citas.entity.Notificacion;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.NotificacionRepository;
import com.clinicavitalis.citas.service.NotificacionSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Tarea programada cada 5 minutos (RF015, RN02):
 * <ul>
 *   <li>Envía las notificaciones PENDIENTE cuya fecha ya llegó; si el canal falla, reintenta hasta 3 veces.</li>
 *   <li>Marca como EXPIRADA la reserva temporal que no se confirmó en 5 minutos y libera el turno.</li>
 * </ul>
 */
@Component
public class NotificacionScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificacionScheduler.class);
    static final int MAX_INTENTOS = 3;

    private final NotificacionRepository notificacionRepository;
    private final CitaRepository citaRepository;
    private final NotificacionSender sender;
    private final Clock clock;

    public NotificacionScheduler(NotificacionRepository notificacionRepository, CitaRepository citaRepository,
                                 NotificacionSender sender, Clock clock) {
        this.notificacionRepository = notificacionRepository;
        this.citaRepository = citaRepository;
        this.sender = sender;
        this.clock = clock;
    }

    /** @return cuántas notificaciones se enviaron en esta pasada */
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
    @Transactional
    public int procesar() {
        LocalDateTime ahora = LocalDateTime.now(clock);
        int expiradas = citaRepository.expirarReservasVencidas(ahora);
        List<Notificacion> pendientes = notificacionRepository.pendientesHasta(EstadoNotificacion.PENDIENTE, ahora);
        int enviadas = 0;
        for (Notificacion notificacion : pendientes) {
            try {
                sender.enviar(notificacion);
                notificacion.marcarEnviada(ahora);
                enviadas++;
            } catch (RuntimeException ex) {
                notificacion.registrarFallo(MAX_INTENTOS);
                log.warn("No se pudo enviar la notificación {}: {}", notificacion.getId(), ex.getMessage());
            }
        }
        if (enviadas > 0 || expiradas > 0) {
            log.info("Planificador: {} avisos enviados, {} reservas expiradas", enviadas, expiradas);
        }
        return enviadas;
    }
}
