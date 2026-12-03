package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.HorarioDTO;
import com.clinicavitalis.citas.dto.HorarioRequestDTO;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.entity.HorarioMedico;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.HorarioMedicoRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.service.impl.HorarioAdminServiceImpl;
import com.clinicavitalis.citas.service.impl.RegistroAuditoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.DayOfWeek;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Horario semanal de los médicos (RF007, RN13–RN15). */
@ExtendWith(MockitoExtension.class)
class HorarioAdminServiceTest {

    /** Jueves 3 de diciembre de 2026, 10:00 en Lima. */
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-03T15:00:00Z"), ZoneId.of("America/Lima"));
    private static final int LUNES = 1;

    @Mock private HorarioMedicoRepository horarioRepository;
    @Mock private MedicoRepository medicoRepository;
    @Mock private CitaRepository citaRepository;
    @Mock private RegistroAuditoria auditoria;

    private HorarioAdminService service;
    private Medico jorge;

    @BeforeEach
    void setUp() {
        service = new HorarioAdminServiceImpl(horarioRepository, medicoRepository, citaRepository, auditoria, RELOJ);
        Especialidad general = new Especialidad("Medicina general", null, 30);
        ReflectionTestUtils.setField(general, "id", 1L);
        jorge = new Medico(general, "045218", "Jorge", "Ramírez Chávez", "C-104");
        ReflectionTestUtils.setField(jorge, "id", 1L);
    }

    private HorarioMedico bloque(long id, String inicio, String fin) {
        HorarioMedico h = new HorarioMedico(jorge, DayOfWeek.MONDAY, LocalTime.parse(inicio), LocalTime.parse(fin));
        ReflectionTestUtils.setField(h, "id", id);
        return h;
    }

    private static HorarioRequestDTO lunes(String inicio, String fin) {
        return new HorarioRequestDTO(LUNES, LocalTime.parse(inicio), LocalTime.parse(fin));
    }

    private static Cita citaEl(String fecha, String hora) {
        Cita cita = mock(Cita.class);
        lenient().when(cita.getFecha()).thenReturn(LocalDate.parse(fecha));
        lenient().when(cita.getHora()).thenReturn(LocalTime.parse(hora));
        return cita;
    }

    @Test
    @DisplayName("Agrega un bloque que solo toca el borde de otro (13:00 a 17:00 después de 08:00 a 13:00)")
    void agregaBloqueContiguo() {
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(jorge));
        when(horarioRepository.findByMedicoIdAndDiaSemanaAndActivoTrueOrderByHoraInicioAsc(1L, LUNES))
                .thenReturn(List.of(bloque(10, "08:00", "13:00")));

        HorarioDTO creado = service.crear(1L, lunes("13:00", "17:00"), "admin");

        assertThat(creado.horaInicio()).isEqualTo(LocalTime.of(13, 0));
        verify(horarioRepository).save(any(HorarioMedico.class));
    }

    @Test
    @DisplayName("RN14: rechaza un bloque que se cruza con otro del mismo día")
    void rechazaCruce() {
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(jorge));
        when(horarioRepository.findByMedicoIdAndDiaSemanaAndActivoTrueOrderByHoraInicioAsc(1L, LUNES))
                .thenReturn(List.of(bloque(10, "08:00", "13:00")));

        assertThatThrownBy(() -> service.crear(1L, lunes("12:00", "15:00"), "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Se cruza");
        verify(horarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN13: la hora de fin debe ser posterior a la de inicio")
    void rechazaRangoInvertido() {
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(jorge));

        assertThatThrownBy(() -> service.crear(1L, lunes("15:00", "09:00"), "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("posterior");
    }

    @Test
    @DisplayName("RN13: el bloque debe alcanzar para al menos una cita de la especialidad")
    void rechazaBloqueMuyCorto() {
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(jorge));

        assertThatThrownBy(() -> service.crear(1L, lunes("08:00", "08:20"), "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("30 minutos");
    }

    @Test
    @DisplayName("RN15: no quita un bloque que tiene citas futuras")
    void rechazaQuitarBloqueConCitas() {
        HorarioMedico manana = bloque(10, "08:00", "13:00");
        when(horarioRepository.findById(10L)).thenReturn(Optional.of(manana));
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(jorge));
        // 7 de diciembre de 2026 es lunes y la cita cae dentro del bloque.
        List<Cita> futuras = List.of(citaEl("2026-12-07", "09:00"));
        when(citaRepository.futurasDelMedico(eq(1L), any(), any(), any())).thenReturn(futuras);

        assertThatThrownBy(() -> service.eliminar(10L, "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("1 cita(s)");
        verify(horarioRepository, never()).delete(any());
    }

    @Test
    @DisplayName("RN15: no recorta un bloque si deja fuera una cita ya reservada")
    void rechazaRecorteQueDejaCitaFuera() {
        HorarioMedico manana = bloque(10, "08:00", "13:00");
        when(horarioRepository.findById(10L)).thenReturn(Optional.of(manana));
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(jorge));
        when(horarioRepository.findByMedicoIdAndDiaSemanaAndActivoTrueOrderByHoraInicioAsc(1L, LUNES))
                .thenReturn(List.of(manana));
        List<Cita> futuras = List.of(citaEl("2026-12-07", "12:00"));
        when(citaRepository.futurasDelMedico(eq(1L), any(), any(), any())).thenReturn(futuras);

        assertThatThrownBy(() -> service.actualizar(10L, lunes("08:00", "11:00"), "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("deja fuera 1");
        assertThat(manana.getHoraFin()).isEqualTo(LocalTime.of(13, 0));
    }

    @Test
    @DisplayName("Quita un bloque sin citas futuras")
    void quitaBloqueLibre() {
        HorarioMedico tarde = bloque(11, "15:00", "19:00");
        when(horarioRepository.findById(11L)).thenReturn(Optional.of(tarde));
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(jorge));
        // La cita es de un martes: no cae en el bloque del lunes.
        List<Cita> futuras = List.of(citaEl("2026-12-08", "16:00"));
        when(citaRepository.futurasDelMedico(eq(1L), any(), any(), any())).thenReturn(futuras);

        service.eliminar(11L, "admin");

        verify(horarioRepository).delete(tarde);
    }
}
