package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.MedicoAdminDTO;
import com.clinicavitalis.citas.dto.MedicoRequestDTO;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.EspecialidadRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.service.impl.MedicoAdminServiceImpl;
import com.clinicavitalis.citas.service.impl.RegistroAuditoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mantenimiento de médicos (RF006, RN10–RN12). */
@ExtendWith(MockitoExtension.class)
class MedicoAdminServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-03T15:00:00Z"), ZoneId.of("America/Lima"));

    @Mock private MedicoRepository medicoRepository;
    @Mock private EspecialidadRepository especialidadRepository;
    @Mock private CitaRepository citaRepository;
    @Mock private RegistroAuditoria auditoria;

    private MedicoAdminService service;
    private Especialidad general;
    private Especialidad pediatria;

    @BeforeEach
    void setUp() {
        service = new MedicoAdminServiceImpl(medicoRepository, especialidadRepository, citaRepository,
                auditoria, RELOJ);
        general = especialidad(1, "Medicina general");
        pediatria = especialidad(2, "Pediatría");
    }

    private static Especialidad especialidad(long id, String nombre) {
        Especialidad e = new Especialidad(nombre, null, 30);
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    private static Medico medico(long id, Especialidad especialidad, String cmp) {
        Medico m = new Medico(especialidad, cmp, "Jorge", "Ramírez Chávez", "C-104");
        ReflectionTestUtils.setField(m, "id", id);
        return m;
    }

    private static MedicoRequestDTO solicitud(String cmp, long idEspecialidad) {
        return new MedicoRequestDTO(cmp, "  rosa  ELENA ", "díaz   vega", idEspecialidad, " c-301 ",
                "987654321", " Rosa.Diaz@Vitalis.pe ");
    }

    @Test
    @DisplayName("Registra al médico con CMP de 6 dígitos, nombres y consultorio ordenados")
    void registraMedico() {
        when(medicoRepository.findByCmp("072455")).thenReturn(Optional.empty());
        when(especialidadRepository.findById(2L)).thenReturn(Optional.of(pediatria));

        MedicoAdminDTO creado = service.crear(solicitud("72455", 2), "admin");

        assertThat(creado.cmp()).isEqualTo("072455");
        assertThat(creado.nombreCompleto()).isEqualTo("Rosa Elena Díaz Vega");
        assertThat(creado.consultorio()).isEqualTo("C-301");
        assertThat(creado.email()).isEqualTo("rosa.diaz@vitalis.pe");
        verify(medicoRepository).save(any(Medico.class));
    }

    @Test
    @DisplayName("RN10: no permite un CMP repetido")
    void rechazaCmpRepetido() {
        when(medicoRepository.findByCmp("045218")).thenReturn(Optional.of(medico(1, general, "045218")));

        assertThatThrownBy(() -> service.crear(solicitud("45218", 1), "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("045218");
        verify(medicoRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN11: no asigna una especialidad dada de baja")
    void rechazaEspecialidadInactiva() {
        pediatria.setActivo(false);
        when(medicoRepository.findByCmp("072455")).thenReturn(Optional.empty());
        when(especialidadRepository.findById(2L)).thenReturn(Optional.of(pediatria));

        assertThatThrownBy(() -> service.crear(solicitud("072455", 2), "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("de baja");
    }

    @Test
    @DisplayName("RN12: no da de baja a un médico con citas por atender")
    void rechazaBajaConCitas() {
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(medico(1, general, "045218")));
        when(citaRepository.futurasDelMedico(eq(1L), any(), any(), any()))
                .thenReturn(List.of(mock(Cita.class), mock(Cita.class)));

        assertThatThrownBy(() -> service.darDeBaja(1L, "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("2 cita(s)");
    }

    @Test
    @DisplayName("RN12: no cambia de especialidad a un médico con citas por atender")
    void rechazaCambioDeEspecialidadConCitas() {
        Medico jorge = medico(1, general, "045218");
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(jorge));
        when(medicoRepository.findByCmp("045218")).thenReturn(Optional.of(jorge));
        when(especialidadRepository.findById(2L)).thenReturn(Optional.of(pediatria));
        when(citaRepository.futurasDelMedico(eq(1L), any(), any(), any())).thenReturn(List.of(mock(Cita.class)));

        assertThatThrownBy(() -> service.actualizar(1L, solicitud("045218", 2), "admin"))
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(jorge.getEspecialidad()).isSameAs(general);
    }

    @Test
    @DisplayName("Baja lógica: el médico sin citas pendientes queda inactivo")
    void bajaLogica() {
        when(medicoRepository.buscarConEspecialidad(1L)).thenReturn(Optional.of(medico(1, general, "045218")));
        when(citaRepository.futurasDelMedico(eq(1L), any(), any(), any())).thenReturn(List.of());

        assertThat(service.darDeBaja(1L, "admin").activo()).isFalse();
        verify(medicoRepository, never()).delete(any());
    }
}
