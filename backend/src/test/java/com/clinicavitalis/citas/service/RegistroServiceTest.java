package com.clinicavitalis.citas.service;

import com.clinicavitalis.citas.dto.RegistroPacienteDTO;
import com.clinicavitalis.citas.dto.TokenResponseDTO;
import com.clinicavitalis.citas.entity.Auditoria;
import com.clinicavitalis.citas.entity.Paciente;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.entity.Sexo;
import com.clinicavitalis.citas.entity.Usuario;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.AuditoriaRepository;
import com.clinicavitalis.citas.repository.PacienteRepository;
import com.clinicavitalis.citas.repository.UsuarioRepository;
import com.clinicavitalis.citas.security.JwtService;
import com.clinicavitalis.citas.service.impl.RegistroServiceImpl;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Autoregistro del paciente (RF001): reglas RN16, RN17 y RN18.
 * Reloj fijo: 04/12/2026 (hora de Lima).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RegistroServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-04T15:00:00Z"), ZoneId.of("America/Lima"));

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PacienteRepository pacienteRepository;
    @Mock private AuditoriaRepository auditoriaRepository;
    @Mock private JwtService jwtService;

    private RegistroService registroService;

    @BeforeEach
    void setUp() {
        registroService = new RegistroServiceImpl(usuarioRepository, pacienteRepository, auditoriaRepository,
                new BCryptPasswordEncoder(4), jwtService, RELOJ);
        when(usuarioRepository.findByUsername(any())).thenReturn(Optional.empty());
        when(pacienteRepository.findByDni(any())).thenReturn(Optional.empty());
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(returnsFirstArg());
        when(pacienteRepository.saveAndFlush(any(Paciente.class))).thenAnswer(returnsFirstArg());
        when(jwtService.generarToken(any(), any())).thenReturn("token-jwt");
        when(jwtService.getVigenciaEnSegundos()).thenReturn(3600L);
    }

    private static RegistroPacienteDTO solicitud(String dni, String correo) {
        return new RegistroPacienteDTO(dni, "  carla   VALDIVIA ", "rojas  pérez", LocalDate.of(1994, 2, 18),
                Sexo.F, "999000003", correo, "Clave2026");
    }

    @Test
    @DisplayName("Paciente nuevo: crea usuario PACIENTE con BCrypt, normaliza el nombre e inicia sesión")
    void registraPacienteNuevo() {
        TokenResponseDTO respuesta = registroService.registrar(solicitud("48372916", " Carla.V@Gmail.com "), "10.0.0.1");

        ArgumentCaptor<Usuario> usuario = ArgumentCaptor.forClass(Usuario.class);
        ArgumentCaptor<Paciente> paciente = ArgumentCaptor.forClass(Paciente.class);
        verify(usuarioRepository).saveAndFlush(usuario.capture());
        verify(pacienteRepository).saveAndFlush(paciente.capture());

        assertThat(usuario.getValue().getUsername()).isEqualTo("carla.v@gmail.com");
        assertThat(usuario.getValue().getRol()).isEqualTo(Rol.PACIENTE);
        assertThat(usuario.getValue().getPasswordHash()).startsWith("$2a$").doesNotContain("Clave2026");
        assertThat(paciente.getValue().getNombres()).isEqualTo("Carla Valdivia");
        assertThat(paciente.getValue().getUsuario()).isSameAs(usuario.getValue());
        assertThat(respuesta.token()).isEqualTo("token-jwt");
        assertThat(respuesta.rol()).isEqualTo("PACIENTE");
        verify(auditoriaRepository).save(any(Auditoria.class));
    }

    @Test
    @DisplayName("RN16: no se crea una segunda cuenta con el mismo correo")
    void rechazaCorreoRepetido() {
        when(usuarioRepository.findByUsername("ana.torres@correo.com"))
                .thenReturn(Optional.of(new Usuario("ana.torres@correo.com", "hash", Rol.PACIENTE)));

        assertThatThrownBy(() -> registroService.registrar(solicitud("12345678", "ana.torres@correo.com"), "ip"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Ya existe una cuenta con ese correo");
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("RN17: un DNI que ya tiene cuenta no puede crear otra")
    void rechazaDniConCuenta() {
        Paciente ana = new Paciente("45781203", "Ana", "Torres", LocalDate.of(1990, 4, 12), Sexo.F, "ana@correo.com");
        ana.setUsuario(new Usuario("ana@correo.com", "hash", Rol.PACIENTE));
        when(pacienteRepository.findByDni("45781203")).thenReturn(Optional.of(ana));

        assertThatThrownBy(() -> registroService.registrar(solicitud("45781203", "otro@correo.com"), "ip"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("ya tiene una cuenta");
    }

    @Test
    @DisplayName("RN17: si recepción ya registró al paciente con el mismo correo, la cuenta se enlaza a él")
    void enlazaPacienteRegistradoPorRecepcion() {
        Paciente luis = new Paciente("45120876", "Luis", "García", LocalDate.of(1985, 6, 3), Sexo.M, "luis.garcia@correo.com");
        when(pacienteRepository.findByDni("45120876")).thenReturn(Optional.of(luis));

        registroService.registrar(solicitud("45120876", "LUIS.GARCIA@correo.com"), "ip");

        ArgumentCaptor<Paciente> paciente = ArgumentCaptor.forClass(Paciente.class);
        verify(pacienteRepository).saveAndFlush(paciente.capture());
        assertThat(paciente.getValue()).isSameAs(luis);
        assertThat(luis.getNombres()).isEqualTo("Luis");
        assertThat(luis.getUsuario().getUsername()).isEqualTo("luis.garcia@correo.com");
    }

    @Test
    @DisplayName("RN17: el DNI de un paciente de la clínica con otro correo no se puede tomar")
    void rechazaDniDeOtroCorreo() {
        Paciente luis = new Paciente("45120876", "Luis", "García", LocalDate.of(1985, 6, 3), Sexo.M, "luis.garcia@correo.com");
        when(pacienteRepository.findByDni("45120876")).thenReturn(Optional.of(luis));

        assertThatThrownBy(() -> registroService.registrar(solicitud("45120876", "intruso@correo.com"), "ip"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Acércate a recepción");
        assertThat(luis.getUsuario()).isNull();
    }

    @Test
    @DisplayName("Rechaza una fecha de nacimiento de más de 120 años")
    void rechazaEdadImposible() {
        RegistroPacienteDTO vieja = new RegistroPacienteDTO("48372916", "Carla", "Rojas", LocalDate.of(1890, 1, 1),
                Sexo.F, null, "carla@correo.com", "Clave2026");

        assertThatThrownBy(() -> registroService.registrar(vieja, "ip"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("fecha de nacimiento");
    }
}
