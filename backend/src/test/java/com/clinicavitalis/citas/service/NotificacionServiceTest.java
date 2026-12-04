package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.entity.CanalCita;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.entity.Notificacion;
import com.clinicavitalis.citas.entity.Paciente;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.entity.Sexo;
import com.clinicavitalis.citas.entity.TipoNotificacion;
import com.clinicavitalis.citas.entity.Usuario;
import com.clinicavitalis.citas.repository.NotificacionRepository;
import com.clinicavitalis.citas.service.impl.NotificacionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Avisos al paciente (RF014, RF015): reglas RN19 y RN20.
 * Reloj fijo: lunes 16/11/2026 a las 10:00 (hora de Lima).
 */
@ExtendWith(MockitoExtension.class)
class NotificacionServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-16T15:00:00Z"), ZoneId.of("America/Lima"));

    @Mock private NotificacionRepository notificacionRepository;
    private NotificacionService servicio;
    private Paciente paciente;
    private Medico medico;

    @BeforeEach
    void setUp() {
        servicio = new NotificacionServiceImpl(notificacionRepository, RELOJ);
        medico = new Medico(new Especialidad("Pediatría", "", 20), "038904", "Luis", "Núñez", "C-201");
        paciente = new Paciente("45781203", "Ana", "Torres", LocalDate.of(1990, 4, 12), Sexo.F, "ana@correo.com");
        paciente.setUsuario(new Usuario("ana@correo.com", "hash", Rol.PACIENTE));
    }

    private Cita cita(LocalDate fecha, LocalTime hora) {
        Cita cita = new Cita(paciente, medico, fecha, hora, CanalCita.PORTAL, paciente.getUsuario());
        cita.confirmar();
        return cita;
    }

    private List<Notificacion> guardadas(int cuantas) {
        ArgumentCaptor<Notificacion> captor = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificacionRepository, times(cuantas)).save(captor.capture());
        return captor.getAllValues();
    }

    @Test
    @DisplayName("RN19: al confirmar se programa la confirmación ahora y el recordatorio 24 horas antes")
    void confirmacionYRecordatorio() {
        servicio.programarConfirmacion(cita(LocalDate.of(2026, 11, 18), LocalTime.of(9, 0)));

        List<Notificacion> avisos = guardadas(2);
        assertThat(avisos.get(0).getTipo()).isEqualTo(TipoNotificacion.CONFIRMACION);
        assertThat(avisos.get(0).getFechaProgramada()).isEqualTo(LocalDateTime.of(2026, 11, 16, 10, 0));
        assertThat(avisos.get(0).getDestinatario()).isEqualTo("ana@correo.com");
        assertThat(avisos.get(1).getTipo()).isEqualTo(TipoNotificacion.RECORDATORIO);
        assertThat(avisos.get(1).getFechaProgramada()).isEqualTo(LocalDateTime.of(2026, 11, 17, 9, 0));
        assertThat(avisos.get(1).getAsunto()).contains("Recordatorio").contains("09:00");
    }

    @Test
    @DisplayName("RN19: si faltan menos de 24 horas no se programa recordatorio")
    void sinRecordatorioSiEsPronto() {
        servicio.programarConfirmacion(cita(LocalDate.of(2026, 11, 16), LocalTime.of(16, 0)));

        assertThat(guardadas(1).get(0).getTipo()).isEqualTo(TipoNotificacion.CONFIRMACION);
    }

    @Test
    @DisplayName("RN20: al reprogramar se anula el recordatorio anterior y se programa uno nuevo")
    void reprogramacionReemplazaRecordatorio() {
        servicio.programarReprogramacion(cita(LocalDate.of(2026, 11, 20), LocalTime.of(10, 0)));

        verify(notificacionRepository).anularPendientes(any(), org.mockito.ArgumentMatchers.eq(TipoNotificacion.RECORDATORIO));
        List<Notificacion> avisos = guardadas(2);
        assertThat(avisos.get(0).getTipo()).isEqualTo(TipoNotificacion.REPROGRAMACION);
        assertThat(avisos.get(1).getFechaProgramada()).isEqualTo(LocalDateTime.of(2026, 11, 19, 10, 0));
    }

    @Test
    @DisplayName("RN20: al cancelar se anula el recordatorio y solo se avisa la cancelación")
    void cancelacionAnulaRecordatorio() {
        servicio.programarCancelacion(cita(LocalDate.of(2026, 11, 20), LocalTime.of(10, 0)));

        verify(notificacionRepository).anularPendientes(any(), org.mockito.ArgumentMatchers.eq(TipoNotificacion.RECORDATORIO));
        assertThat(guardadas(1).get(0).getTipo()).isEqualTo(TipoNotificacion.CANCELACION);
        verify(notificacionRepository, never()).deleteAll();
    }
}
