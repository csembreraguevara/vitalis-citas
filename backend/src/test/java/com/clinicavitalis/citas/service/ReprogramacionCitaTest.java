package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.CitaDTO;
import com.clinicavitalis.citas.entity.CanalCita;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.entity.EstadoCita;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.entity.Paciente;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.entity.Sexo;
import com.clinicavitalis.citas.entity.Usuario;
import com.clinicavitalis.citas.exception.HorarioOcupadoException;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.repository.PacienteRepository;
import com.clinicavitalis.citas.repository.UsuarioRepository;
import com.clinicavitalis.citas.service.impl.CitaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reprogramación de citas (RF011): RN03 para la cita actual y RN01, RN04 y RN06 para el turno nuevo.
 * Reloj fijo: lunes 16/11/2026 a las 10:00 (hora de Lima). La cita original es el miércoles 18 a las 09:00.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReprogramacionCitaTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-16T15:00:00Z"), ZoneId.of("America/Lima"));
    private static final LocalDate MIERCOLES = LocalDate.of(2026, 11, 18);
    private static final LocalDate VIERNES = LocalDate.of(2026, 11, 20);
    private static final LocalTime NUEVE = LocalTime.of(9, 0);
    private static final LocalTime DIEZ = LocalTime.of(10, 0);
    private static final String ANA = "ana.torres@correo.com";

    @Mock private CitaRepository citaRepository;
    @Mock private MedicoRepository medicoRepository;
    @Mock private PacienteRepository pacienteRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private DisponibilidadService disponibilidadService;

    private CitaService citaService;
    private Cita cita;

    @BeforeEach
    void setUp() {
        citaService = new CitaServiceImpl(citaRepository, medicoRepository, pacienteRepository,
                usuarioRepository, disponibilidadService, RELOJ);
        Medico medico = new Medico(new Especialidad("Medicina general", "", 30), "045218", "Jorge", "Ramírez", "C-104");
        Usuario usuario = new Usuario(ANA, "hash", Rol.PACIENTE);
        Paciente paciente = new Paciente("45781203", "Ana", "Torres", LocalDate.of(1990, 4, 12), Sexo.F, ANA);
        paciente.setUsuario(usuario);

        cita = new Cita(paciente, medico, MIERCOLES, NUEVE, CanalCita.PORTAL, usuario);
        cita.confirmar();
        when(citaRepository.buscarDetalle(7L)).thenReturn(Optional.of(cita));
        when(disponibilidadService.turnosDelDia(any(), any())).thenReturn(List.of(NUEVE, LocalTime.of(9, 30), DIEZ));
        when(citaRepository.existsByMedicoIdAndFechaAndHoraAndEstadoIn(any(), any(), any(), any())).thenReturn(false);
    }

    @Test
    @DisplayName("Mueve la cita confirmada a un turno libre del mismo médico")
    void reprogramaATurnoLibre() {
        CitaDTO resultado = citaService.reprogramar(7L, VIERNES, DIEZ, ANA, Rol.PACIENTE);

        assertThat(cita.getFecha()).isEqualTo(VIERNES);
        assertThat(cita.getHora()).isEqualTo(DIEZ);
        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CONFIRMADA);
        assertThat(resultado).isNotNull();
        verify(citaRepository).saveAndFlush(cita);
    }

    @Test
    @DisplayName("Un paciente no puede reprogramar la cita de otro (403)")
    void rechazaCitaAjena() {
        assertThatThrownBy(() -> citaService.reprogramar(7L, VIERNES, DIEZ, "otro@correo.com", Rol.PACIENTE))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(cita.getFecha()).isEqualTo(MIERCOLES);
    }

    @Test
    @DisplayName("Recepción sí puede reprogramar la cita de cualquier paciente")
    void recepcionReprograma() {
        citaService.reprogramar(7L, VIERNES, DIEZ, "recepcion01", Rol.RECEPCIONISTA);
        assertThat(cita.getFecha()).isEqualTo(VIERNES);
    }

    @Test
    @DisplayName("RN03: no se reprograma con menos de 2 horas de anticipación")
    void rechazaMenosDeDosHoras() {
        Cita hoy = new Cita(cita.getPaciente(), cita.getMedico(), LocalDate.of(2026, 11, 16), LocalTime.of(11, 30),
                CanalCita.PORTAL, cita.getRegistradoPor());
        hoy.confirmar();
        when(citaRepository.buscarDetalle(8L)).thenReturn(Optional.of(hoy));

        assertThatThrownBy(() -> citaService.reprogramar(8L, VIERNES, DIEZ, ANA, Rol.PACIENTE))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("2 horas antes");
    }

    @Test
    @DisplayName("RN01: si el turno nuevo está ocupado responde 409 y la cita no cambia")
    void rechazaTurnoOcupado() {
        when(citaRepository.existsByMedicoIdAndFechaAndHoraAndEstadoIn(any(), eq(VIERNES), eq(DIEZ), any())).thenReturn(true);

        assertThatThrownBy(() -> citaService.reprogramar(7L, VIERNES, DIEZ, ANA, Rol.PACIENTE))
                .isInstanceOf(HorarioOcupadoException.class);
        assertThat(cita.getFecha()).isEqualTo(MIERCOLES);
        verify(citaRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("RN06: la hora nueva debe ser un turno del horario del médico")
    void rechazaHoraFueraDeTurno() {
        assertThatThrownBy(() -> citaService.reprogramar(7L, VIERNES, LocalTime.of(18, 0), ANA, Rol.PACIENTE))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("turno del médico");
    }

    @Test
    @DisplayName("RN04: no se reprograma a más de 60 días")
    void rechazaMasDeSesentaDias() {
        assertThatThrownBy(() -> citaService.reprogramar(7L, LocalDate.of(2027, 2, 1), DIEZ, ANA, Rol.PACIENTE))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("60 días");
    }

    @Test
    @DisplayName("Rechaza la misma fecha y hora, y las citas que no están confirmadas")
    void rechazaSinCambioOPendiente() {
        assertThatThrownBy(() -> citaService.reprogramar(7L, MIERCOLES, NUEVE, ANA, Rol.PACIENTE))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("distinta");

        Cita pendiente = new Cita(cita.getPaciente(), cita.getMedico(), VIERNES, NUEVE, CanalCita.PORTAL,
                cita.getRegistradoPor());
        when(citaRepository.buscarDetalle(9L)).thenReturn(Optional.of(pendiente));
        assertThatThrownBy(() -> citaService.reprogramar(9L, VIERNES, DIEZ, ANA, Rol.PACIENTE))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("confirmadas");
    }
}
