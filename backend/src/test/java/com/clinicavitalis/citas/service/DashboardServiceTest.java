package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.DashboardDTOs.ConteoCanal;
import com.clinicavitalis.citas.dto.DashboardDTOs.ConteoEspecialidad;
import com.clinicavitalis.citas.dto.DashboardDTOs.ConteoFechaEstado;
import com.clinicavitalis.citas.dto.DashboardDTOs.DashboardAdmin;
import com.clinicavitalis.citas.dto.DashboardDTOs.ResumenDia;
import com.clinicavitalis.citas.entity.CanalCita;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.entity.EstadoCita;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.entity.Paciente;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.entity.Sexo;
import com.clinicavitalis.citas.exception.RecursoNoEncontradoException;
import com.clinicavitalis.citas.repository.AgendaRepository;
import com.clinicavitalis.citas.repository.DashboardRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.service.impl.DashboardServiceImpl;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/**
 * Indicadores del dashboard con las fórmulas del informe (OE1, OE4 y ocupación).
 * Reloj fijo: miércoles 18/11/2026 a las 10:00 (hora de Lima).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DashboardServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-18T15:00:00Z"), ZoneId.of("America/Lima"));
    private static final LocalDate HOY = LocalDate.of(2026, 11, 18);

    @Mock private DashboardRepository dashboardRepository;
    @Mock private AgendaRepository agendaRepository;
    @Mock private MedicoRepository medicoRepository;
    @Mock private DisponibilidadService disponibilidadService;

    private DashboardService servicio;
    private Medico medico;
    private Paciente paciente;

    @BeforeEach
    void setUp() {
        servicio = new DashboardServiceImpl(dashboardRepository, agendaRepository, medicoRepository, disponibilidadService, RELOJ);
        medico = new Medico(new Especialidad("Pediatría", "", 20), "038904", "Luis", "Núñez", "C-201");
        paciente = new Paciente("45781203", "Ana", "Torres", LocalDate.of(1990, 4, 12), Sexo.F, "ana@correo.com");
        when(dashboardRepository.contarPorFechaYEstado(any(), any())).thenReturn(Collections.emptyList());
        when(dashboardRepository.contarPorCanal(any(), any())).thenReturn(Collections.emptyList());
        when(dashboardRepository.contarPorEspecialidad(any(), any())).thenReturn(Collections.emptyList());
        when(medicoRepository.buscarActivos(null)).thenReturn(List.of(medico));
        when(agendaRepository.citasDelDia(any(), any())).thenReturn(List.of());
    }

    private Cita cita(LocalTime hora, EstadoCita estado) {
        Cita c = new Cita(paciente, medico, HOY, hora, CanalCita.PORTAL, null);
        if (estado != EstadoCita.PENDIENTE) c.confirmar();
        if (estado == EstadoCita.ATENDIDA) c.marcarAtendida();
        if (estado == EstadoCita.NO_ASISTIO) c.marcarNoAsistio();
        return c;
    }

    @Test
    @DisplayName("OE4 y OE1: inasistencia sobre citas resueltas y porcentaje de reservas por el portal")
    void indicadoresDeTreintaDias() {
        when(dashboardRepository.contarPorFechaYEstado(eq(HOY.minusDays(29)), eq(HOY))).thenReturn(List.of(
                new ConteoFechaEstado(HOY.minusDays(3), EstadoCita.ATENDIDA, 17),
                new ConteoFechaEstado(HOY.minusDays(2), EstadoCita.NO_ASISTIO, 3),
                new ConteoFechaEstado(HOY.minusDays(1), EstadoCita.CANCELADA, 4)));
        when(dashboardRepository.contarPorCanal(eq(HOY.minusDays(29)), eq(HOY))).thenReturn(List.of(
                new ConteoCanal(CanalCita.PORTAL, 9), new ConteoCanal(CanalCita.RECEPCION, 3)));

        DashboardAdmin d = servicio.administrador();

        assertThat(d.tasaInasistencia()).isEqualTo(15.0);   // 3 / (17 + 3)
        assertThat(d.porcentajePortal()).isEqualTo(75.0);   // 9 / 12
        assertThat(d.canceladas30()).isEqualTo(4);
        assertThat(d.serie()).hasSize(34);                  // 27 días atrás, hoy y 6 adelante
    }

    @Test
    @DisplayName("Ocupación de la semana: citas que ocupan turno sobre turnos de los horarios")
    void ocupacionPorEspecialidad() {
        // el médico ofrece 10 turnos solo el lunes 16
        when(disponibilidadService.turnosDelDia(eq(medico), any())).thenAnswer(inv ->
                inv.getArgument(1).equals(LocalDate.of(2026, 11, 16))
                        ? java.util.stream.IntStream.range(0, 10).mapToObj(i -> LocalTime.of(8, 0).plusMinutes(20L * i)).toList()
                        : List.of());
        when(dashboardRepository.contarPorEspecialidad(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 22)))
                .thenReturn(List.of(new ConteoEspecialidad("Pediatría", 4)));

        DashboardAdmin d = servicio.administrador();

        assertThat(d.ocupacion()).singleElement().satisfies(o -> {
            assertThat(o.especialidad()).isEqualTo("Pediatría");
            assertThat(o.turnos()).isEqualTo(10);
            assertThat(o.porcentaje()).isEqualTo(40.0);
        });
        assertThat(d.ocupacionSemana()).isEqualTo(40.0);
    }

    @Test
    @DisplayName("Resumen de recepción: totales del día y la siguiente cita por atender")
    void resumenDeRecepcion() {
        when(agendaRepository.citasDelDia(eq(HOY), isNull())).thenReturn(List.of(
                cita(LocalTime.of(8, 0), EstadoCita.ATENDIDA), cita(LocalTime.of(8, 30), EstadoCita.NO_ASISTIO),
                cita(LocalTime.of(9, 0), EstadoCita.CONFIRMADA), cita(LocalTime.of(11, 0), EstadoCita.CONFIRMADA)));

        ResumenDia r = servicio.resumenDelDia("recepcion01", Rol.RECEPCIONISTA);

        assertThat(r.total()).isEqualTo(4);
        assertThat(r.atendidas()).isEqualTo(1);
        assertThat(r.noAsistio()).isEqualTo(1);
        assertThat(r.porAtender()).isEqualTo(2);
        assertThat(r.siguiente().hora()).isEqualTo(LocalTime.of(11, 0)); // la de las 9:00 ya pasó hace más de 30 min
    }

    @Test
    @DisplayName("El médico sin ficha asociada recibe 404; el porcentaje sin base es 0")
    void medicoSinFicha() {
        when(agendaRepository.medicoDeUsuario("sinficha")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.resumenDelDia("sinficha", Rol.MEDICO))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(servicio.administrador().tasaInasistencia()).isZero();
    }
}
