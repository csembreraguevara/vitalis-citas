package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.EspecialidadAdminDTO;
import com.clinicavitalis.citas.dto.EspecialidadRequestDTO;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.EspecialidadRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.service.impl.EspecialidadAdminServiceImpl;
import com.clinicavitalis.citas.service.impl.RegistroAuditoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mantenimiento de especialidades (RF005, RN07–RN09). */
@ExtendWith(MockitoExtension.class)
class EspecialidadAdminServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-03T15:00:00Z"), ZoneId.of("America/Lima"));

    @Mock private EspecialidadRepository especialidadRepository;
    @Mock private MedicoRepository medicoRepository;
    @Mock private CitaRepository citaRepository;
    @Mock private RegistroAuditoria auditoria;

    private EspecialidadAdminService service;

    @BeforeEach
    void setUp() {
        service = new EspecialidadAdminServiceImpl(especialidadRepository, medicoRepository, citaRepository,
                auditoria, RELOJ);
    }

    private static Especialidad especialidad(long id, String nombre, int duracion) {
        Especialidad e = new Especialidad(nombre, null, duracion);
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    @Test
    @DisplayName("Crea la especialidad con el nombre ordenado y deja auditoría")
    void creaEspecialidad() {
        when(especialidadRepository.findByNombreIgnoreCase("Cardiología")).thenReturn(Optional.empty());

        EspecialidadAdminDTO creada = service.crear(
                new EspecialidadRequestDTO("  cardiología  ", " Corazón   y presión ", 30), "admin");

        ArgumentCaptor<Especialidad> guardada = ArgumentCaptor.forClass(Especialidad.class);
        verify(especialidadRepository).save(guardada.capture());
        assertThat(creada.nombre()).isEqualTo("Cardiología");
        assertThat(guardada.getValue().getDescripcion()).isEqualTo("Corazón y presión");
        verify(auditoria).registrar(eq("admin"), eq("CREAR_ESPECIALIDAD"), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("RN07: no permite dos especialidades con el mismo nombre")
    void rechazaNombreRepetido() {
        when(especialidadRepository.findByNombreIgnoreCase("Pediatría"))
                .thenReturn(Optional.of(especialidad(2, "Pediatría", 20)));

        assertThatThrownBy(() -> service.crear(new EspecialidadRequestDTO("pediatría", null, 20), "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Ya existe");
        verify(especialidadRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN07: una especialidad puede guardarse con su mismo nombre")
    void permiteRenombrarseASiMisma() {
        Especialidad pediatria = especialidad(2, "Pediatría", 20);
        when(especialidadRepository.findById(2L)).thenReturn(Optional.of(pediatria));
        when(especialidadRepository.findByNombreIgnoreCase("Pediatría")).thenReturn(Optional.of(pediatria));

        EspecialidadAdminDTO resultado = service.actualizar(2L,
                new EspecialidadRequestDTO("Pediatría", "Niños y adolescentes", 20), "admin");

        assertThat(resultado.descripcion()).isEqualTo("Niños y adolescentes");
    }

    @Test
    @DisplayName("RN08: no cambia la duración si hay citas futuras en la especialidad")
    void rechazaCambioDeDuracionConCitas() {
        Especialidad general = especialidad(1, "Medicina general", 30);
        when(especialidadRepository.findById(1L)).thenReturn(Optional.of(general));
        when(especialidadRepository.findByNombreIgnoreCase("Medicina general")).thenReturn(Optional.of(general));
        when(citaRepository.contarFuturasDeEspecialidad(eq(1L), any(), any(), any())).thenReturn(4L);

        assertThatThrownBy(() -> service.actualizar(1L,
                new EspecialidadRequestDTO("Medicina general", null, 20), "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("4 cita(s)");
        assertThat(general.getDuracionCitaMin()).isEqualTo(30);
    }

    @Test
    @DisplayName("RN09: no da de baja una especialidad con médicos activos")
    void rechazaBajaConMedicos() {
        when(especialidadRepository.findById(1L)).thenReturn(Optional.of(especialidad(1, "Medicina general", 30)));
        when(medicoRepository.countByEspecialidadIdAndActivoTrue(1L)).thenReturn(2L);

        assertThatThrownBy(() -> service.darDeBaja(1L, "admin"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("2 médico(s)");
    }

    @Test
    @DisplayName("Baja lógica: la especialidad sin médicos queda inactiva, no se borra")
    void bajaLogica() {
        Especialidad odontologia = especialidad(4, "Odontología", 30);
        when(especialidadRepository.findById(4L)).thenReturn(Optional.of(odontologia));
        when(medicoRepository.countByEspecialidadIdAndActivoTrue(4L)).thenReturn(0L);

        EspecialidadAdminDTO resultado = service.darDeBaja(4L, "admin");

        assertThat(resultado.activo()).isFalse();
        verify(especialidadRepository, never()).delete(any());
    }
}
