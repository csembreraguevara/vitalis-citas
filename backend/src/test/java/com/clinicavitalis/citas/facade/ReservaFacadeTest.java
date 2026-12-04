package com.clinicavitalis.citas.facade;

import com.clinicavitalis.citas.dto.CitaDTO;
import com.clinicavitalis.citas.dto.CitaRequestDTO;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.exception.HorarioOcupadoException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.service.CitaService;
import com.clinicavitalis.citas.service.NotificacionService;
import com.clinicavitalis.citas.service.impl.RegistroAuditoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Patrón Facade: la fachada coordina la cita, los avisos y la auditoría en una sola operación. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReservaFacadeTest {

    @Mock private CitaService citaService;
    @Mock private NotificacionService notificacionService;
    @Mock private RegistroAuditoria auditoria;
    @Mock private CitaRepository citaRepository;

    private ReservaFacade facade;
    private final Cita entidad = mock(Cita.class);

    @BeforeEach
    void setUp() {
        facade = new ReservaFacade(citaService, notificacionService, auditoria, citaRepository);
        when(citaRepository.buscarDetalle(5L)).thenReturn(Optional.of(entidad));
    }

    private static CitaDTO dto(String estado) {
        return new CitaDTO(5L, LocalDate.of(2026, 12, 9), LocalTime.of(9, 0), estado, "PORTAL", 1L,
                "Jorge Ramírez", "Medicina general", "C-104", "Ana Torres", null, null);
    }

    @Test
    @DisplayName("La reserva del paciente (PENDIENTE) se audita pero aún no genera avisos")
    void reservaPendienteSinAvisos() {
        when(citaService.reservar(any(), anyString(), eq(Rol.PACIENTE))).thenReturn(dto("PENDIENTE"));

        facade.reservar(new CitaRequestDTO(1L, LocalDate.of(2026, 12, 9), LocalTime.of(9, 0), null, null), "ana", Rol.PACIENTE);

        verify(notificacionService, never()).programarConfirmacion(any());
        verify(auditoria).registrar(eq("ana"), eq("RESERVAR_CITA"), eq("cita"), eq(5L), anyString());
    }

    @Test
    @DisplayName("Confirmar y reprogramar generan sus avisos y quedan auditados")
    void confirmarYReprogramar() {
        when(citaService.confirmar(5L, "ana")).thenReturn(dto("CONFIRMADA"));
        when(citaService.reprogramar(eq(5L), any(), any(), eq("ana"), eq(Rol.PACIENTE))).thenReturn(dto("CONFIRMADA"));

        facade.confirmar(5L, "ana");
        facade.reprogramar(5L, LocalDate.of(2026, 12, 11), LocalTime.of(10, 0), "ana", Rol.PACIENTE);

        verify(notificacionService).programarConfirmacion(entidad);
        verify(notificacionService).programarReprogramacion(entidad);
        verify(auditoria).registrar(eq("ana"), eq("CONFIRMAR_CITA"), eq("cita"), eq(5L), anyString());
        verify(auditoria).registrar(eq("ana"), eq("REPROGRAMAR_CITA"), eq("cita"), eq(5L), anyString());
    }

    @Test
    @DisplayName("Si la regla de la cita falla, no se generan avisos ni auditoría")
    void falloSinEfectos() {
        when(citaService.cancelar(5L, "viaje", "ana", Rol.PACIENTE)).thenThrow(new HorarioOcupadoException());

        assertThatThrownBy(() -> facade.cancelar(5L, "viaje", "ana", Rol.PACIENTE))
                .isInstanceOf(HorarioOcupadoException.class);
        verifyNoInteractions(notificacionService, auditoria);
    }
}
