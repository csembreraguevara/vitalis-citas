package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.entity.Notificacion;
import com.clinicavitalis.citas.service.NotificacionSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Envío simulado: escribe el aviso en la bitácora de auditoría (Logback) en lugar de mandar un correo.
 * Es la implementación disponible mientras la clínica no tenga una cuenta SMTP; una implementación con
 * Spring Mail puede reemplazarla sin cambiar el planificador.
 */
@Component
public class BitacoraNotificacionSender implements NotificacionSender {

    private static final Logger log = LoggerFactory.getLogger(BitacoraNotificacionSender.class);

    @Override
    public void enviar(Notificacion notificacion) {
        log.info("Aviso {} de la cita {} para {}: {}", notificacion.getTipo(), notificacion.getCita().getId(),
                ocultar(notificacion.getDestinatario()), notificacion.getAsunto());
    }

    /** "ana.torres@correo.com" -> "an***@correo.com": la bitácora no guarda el correo completo (Ley 29733). */
    public static String ocultar(String correo) {
        int arroba = correo == null ? -1 : correo.indexOf('@');
        if (arroba < 0) {
            return "***";
        }
        return correo.substring(0, Math.min(2, arroba)) + "***" + correo.substring(arroba);
    }
}
