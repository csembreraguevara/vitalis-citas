package com.clinicavitalis.citas.scheduler;

import com.clinicavitalis.citas.entity.EstadoNotificacion;
import com.clinicavitalis.citas.entity.Notificacion;
import com.clinicavitalis.citas.entity.TipoNotificacion;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.NotificacionRepository;
import com.clinicavitalis.citas.service.NotificacionSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Planificador de avisos (RF015) y expiración de reservas (RN02). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificacionSchedulerTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-16T15:00:00Z"), ZoneId.of("America/Lima"));
    private static final LocalDateTime AHORA = LocalDateTime.now(RELOJ);

    @Mock private NotificacionRepository notificacionRepository;
    @Mock private CitaRepository citaRepository;
    @Mock private NotificacionSender sender;
    private NotificacionScheduler planificador;

    @BeforeEach
    void setUp() {
        planificador = new NotificacionScheduler(notificacionRepository, citaRepository, sender, RELOJ);
    }

    @Test
    @DisplayName("Envía los avisos vencidos, los marca ENVIADO y expira las reservas sin confirmar")
    void enviaPendientes() {
        Notificacion uno = new Notificacion(null, TipoNotificacion.CONFIRMACION, "a@correo.com", "Asunto", AHORA);
        Notificacion dos = new Notificacion(null, TipoNotificacion.RECORDATORIO, "a@correo.com", "Asunto", AHORA);
        when(notificacionRepository.pendientesHasta(EstadoNotificacion.PENDIENTE, AHORA)).thenReturn(List.of(uno, dos));

        int enviadas = planificador.procesar();

        assertThat(enviadas).isEqualTo(2);
        assertThat(uno.getEstado()).isEqualTo(EstadoNotificacion.ENVIADO);
        assertThat(dos.getFechaEnvio()).isEqualTo(AHORA);
        verify(citaRepository).expirarReservasVencidas(AHORA);
    }

    @Test
    @DisplayName("Si el canal falla, reintenta y tras 3 intentos la deja FALLIDO")
    void reintentaHastaTres() {
        Notificacion aviso = new Notificacion(null, TipoNotificacion.CONFIRMACION, "a@correo.com", "Asunto", AHORA);
        when(notificacionRepository.pendientesHasta(eq(EstadoNotificacion.PENDIENTE), any())).thenReturn(List.of(aviso));
        doThrow(new IllegalStateException("SMTP caído")).when(sender).enviar(aviso);

        planificador.procesar();
        planificador.procesar();
        assertThat(aviso.getEstado()).isEqualTo(EstadoNotificacion.PENDIENTE);
        planificador.procesar();
        assertThat(aviso.getEstado()).isEqualTo(EstadoNotificacion.FALLIDO);
    }

    @Test
    @DisplayName("La bitácora no guarda el correo completo del paciente")
    void ocultaCorreo() {
        assertThat(com.clinicavitalis.citas.service.impl.BitacoraNotificacionSender.ocultar("ana.torres@correo.com"))
                .isEqualTo("an***@correo.com");
    }
}
