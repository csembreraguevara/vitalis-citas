package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.Notificacion;
import com.clinicavitalis.citas.entity.TipoNotificacion;
import com.clinicavitalis.citas.repository.NotificacionRepository;
import com.clinicavitalis.citas.service.NotificacionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Registra los avisos de cada cita (RF014, RF015):
 * <ul>
 *   <li>RN19: al confirmarse una cita se programa la confirmación (inmediata) y el recordatorio 24 horas antes;
 *       si faltan menos de 24 horas, el recordatorio no se programa.</li>
 *   <li>RN20: al reprogramar o cancelar se anula el recordatorio pendiente, para que el paciente no reciba
 *       un aviso de una fecha que ya no vale.</li>
 * </ul>
 */
@Service
public class NotificacionServiceImpl implements NotificacionService {

    static final int HORAS_RECORDATORIO = 24;
    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'a las' HH:mm", Locale.forLanguageTag("es-PE"));

    private final NotificacionRepository notificacionRepository;
    private final Clock clock;

    public NotificacionServiceImpl(NotificacionRepository notificacionRepository, Clock clock) {
        this.notificacionRepository = notificacionRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void programarConfirmacion(Cita cita) {
        guardar(cita, TipoNotificacion.CONFIRMACION, "Tu cita quedó confirmada para el ", ahora());
        programarRecordatorio(cita);
    }

    @Override
    @Transactional
    public void programarReprogramacion(Cita cita) {
        notificacionRepository.anularPendientes(cita.getId(), TipoNotificacion.RECORDATORIO);
        guardar(cita, TipoNotificacion.REPROGRAMACION, "Tu cita se cambió al ", ahora());
        programarRecordatorio(cita);
    }

    @Override
    @Transactional
    public void programarCancelacion(Cita cita) {
        notificacionRepository.anularPendientes(cita.getId(), TipoNotificacion.RECORDATORIO);
        guardar(cita, TipoNotificacion.CANCELACION, "Se canceló tu cita del ", ahora());
    }

    private void programarRecordatorio(Cita cita) {
        LocalDateTime momento = cita.getFechaHora().minusHours(HORAS_RECORDATORIO);
        if (momento.isAfter(ahora())) {
            guardar(cita, TipoNotificacion.RECORDATORIO, "Recordatorio: tienes cita el ", momento);
        }
    }

    private void guardar(Cita cita, TipoNotificacion tipo, String prefijo, LocalDateTime programada) {
        String asunto = prefijo + cita.getFechaHora().format(FORMATO);
        notificacionRepository.save(new Notificacion(cita, tipo, cita.getPaciente().getEmail(),
                asunto.length() > 150 ? asunto.substring(0, 150) : asunto, programada));
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(clock);
    }
}
