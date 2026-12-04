package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.UsuarioDTOs.NuevoUsuario;
import com.clinicavitalis.citas.dto.UsuarioDTOs.UsuarioAdmin;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.entity.Usuario;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.repository.PacienteRepository;
import com.clinicavitalis.citas.repository.UsuarioRepository;
import com.clinicavitalis.citas.service.impl.RegistroAuditoria;
import com.clinicavitalis.citas.service.impl.UsuarioAdminServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mantenimiento de usuarios: reglas RN21 a RN24. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UsuarioAdminServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-04T15:00:00Z"), ZoneId.of("America/Lima"));

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private MedicoRepository medicoRepository;
    @Mock private PacienteRepository pacienteRepository;
    @Mock private RegistroAuditoria auditoria;
    private UsuarioAdminService servicio;

    @BeforeEach
    void setUp() {
        servicio = new UsuarioAdminServiceImpl(usuarioRepository, medicoRepository, pacienteRepository,
                new BCryptPasswordEncoder(4), auditoria, RELOJ);
        when(usuarioRepository.findByUsernameIgnoreCase(any())).thenReturn(Optional.empty());
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(returnsFirstArg());
    }

    @Test
    @DisplayName("Crea la cuenta de un recepcionista con BCrypt y la audita")
    void creaRecepcionista() {
        UsuarioAdmin creado = servicio.crear(new NuevoUsuario("recepcion02", "Clave2026", Rol.RECEPCIONISTA, null), "admin");

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).startsWith("$2a$");
        assertThat(creado.rol()).isEqualTo(Rol.RECEPCIONISTA);
        assertThat(creado.activo()).isTrue();
        verify(auditoria).registrar(eq("admin"), eq("CREAR_USUARIO"), eq("usuario"), any(), anyString());
    }

    @Test
    @DisplayName("RN21: no se repite el usuario, sin importar mayúsculas")
    void rechazaUsuarioRepetido() {
        when(usuarioRepository.findByUsernameIgnoreCase("ADMIN")).thenReturn(Optional.of(new Usuario("admin", "h", Rol.ADMIN)));

        assertThatThrownBy(() -> servicio.crear(new NuevoUsuario("ADMIN", "Clave2026", Rol.ADMIN, null), "admin"))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Ya existe");
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("RN22: los pacientes no se crean aquí y un médico solo tiene una cuenta")
    void reglasDeCuentaDeMedico() {
        assertThatThrownBy(() -> servicio.crear(new NuevoUsuario("paciente9", "Clave2026", Rol.PACIENTE, null), "admin"))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("portal");

        Medico medico = new Medico(new Especialidad("Pediatría", "", 20), "038904", "Luis", "Núñez", "C-201");
        medico.setUsuario(new Usuario("lnunez", "h", Rol.MEDICO));
        when(medicoRepository.findById(3L)).thenReturn(Optional.of(medico));
        assertThatThrownBy(() -> servicio.crear(new NuevoUsuario("lnunez2", "Clave2026", Rol.MEDICO, 3L), "admin"))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("ya tiene la cuenta");
    }

    @Test
    @DisplayName("RN22: la cuenta nueva del médico queda enlazada a su ficha")
    void enlazaMedico() {
        Medico medico = new Medico(new Especialidad("Pediatría", "", 20), "038904", "Luis", "Núñez", "C-201");
        when(medicoRepository.findById(3L)).thenReturn(Optional.of(medico));

        UsuarioAdmin creado = servicio.crear(new NuevoUsuario("lnunez", "Clave2026", Rol.MEDICO, 3L), "admin");

        assertThat(medico.getUsuario()).isNotNull();
        assertThat(medico.getUsuario().getUsername()).isEqualTo("lnunez");
        assertThat(creado.vinculo()).contains("Luis Núñez");
    }

    @Test
    @DisplayName("RN23: el administrador no puede desactivar su propia cuenta")
    void noSeDesactivaASiMismo() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(new Usuario("admin", "h", Rol.ADMIN)));

        assertThatThrownBy(() -> servicio.desactivar(1L, "admin"))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("propia");
    }

    @Test
    @DisplayName("RN24: no se desactiva al último administrador activo")
    void quedaUnAdministrador() {
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(new Usuario("admin2", "h", Rol.ADMIN)));
        when(usuarioRepository.countByRolAndActivoTrue(Rol.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> servicio.desactivar(2L, "otro.admin"))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("al menos un administrador");
    }

    @Test
    @DisplayName("Desbloquear y cambiar la clave levantan el bloqueo por intentos fallidos")
    void desbloqueaYCambiaClave() {
        Usuario bloqueado = new Usuario("jramirez", "hashViejo", Rol.MEDICO);
        LocalDateTime ahora = LocalDateTime.now(RELOJ);
        for (int i = 0; i < 5; i++) bloqueado.registrarIntentoFallido(5, 15, ahora);
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(bloqueado));
        assertThat(bloqueado.estaBloqueado(ahora)).isTrue();

        assertThat(servicio.desbloquear(3L, "admin").bloqueado()).isFalse();

        for (int i = 0; i < 5; i++) bloqueado.registrarIntentoFallido(5, 15, ahora);
        servicio.cambiarClave(3L, "Nueva2026", "admin");
        assertThat(bloqueado.estaBloqueado(ahora)).isFalse();
        assertThat(new BCryptPasswordEncoder().matches("Nueva2026", bloqueado.getPasswordHash())).isTrue();
    }
}
