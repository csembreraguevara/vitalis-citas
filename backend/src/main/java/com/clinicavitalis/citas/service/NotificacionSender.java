package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.entity.Notificacion;

/**
 * Canal por el que sale un aviso al paciente. Abstracción para cumplir el principio de sustitución de Liskov
 * y el de inversión de dependencias: el planificador no sabe si el aviso sale por correo, WhatsApp o bitácora.
 */
public interface NotificacionSender {

    /**
     * Envía el aviso.
     *
     * @throws RuntimeException si el canal falla; el planificador registra el intento y lo reintenta
     */
    void enviar(Notificacion notificacion);
}
