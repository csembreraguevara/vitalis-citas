package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.dto.RegistroPacienteDTO;
import com.clinicavitalis.citas.dto.TokenResponseDTO;
import com.clinicavitalis.citas.entity.Auditoria;
import com.clinicavitalis.citas.entity.Paciente;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.entity.Usuario;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.AuditoriaRepository;
import com.clinicavitalis.citas.repository.PacienteRepository;
import com.clinicavitalis.citas.repository.UsuarioRepository;
import com.clinicavitalis.citas.security.JwtService;
import com.clinicavitalis.citas.service.RegistroService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Autoregistro del paciente (RF001):
 * <ul>
 *   <li>RN16: el correo es el usuario y no se repite.</li>
 *   <li>RN17: un DNI tiene como máximo una cuenta. Si recepción ya registró al paciente sin cuenta,
 *       la cuenta se enlaza a ese paciente solo si el correo coincide con el que dio en la clínica;
 *       así nadie se apropia de los datos de otra persona conociendo solo su DNI.</li>
 *   <li>RN18: la contraseña tiene al menos 8 caracteres con letras y números y se guarda con BCrypt.</li>
 * </ul>
 */
@Service
public class RegistroServiceImpl implements RegistroService {

    private static final Logger log = LoggerFactory.getLogger(RegistroServiceImpl.class);
    static final int EDAD_MAXIMA = 120;

    private final UsuarioRepository usuarioRepository;
    private final PacienteRepository pacienteRepository;
    private final AuditoriaRepository auditoriaRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    public RegistroServiceImpl(UsuarioRepository usuarioRepository, PacienteRepository pacienteRepository,
                               AuditoriaRepository auditoriaRepository, PasswordEncoder passwordEncoder,
                               JwtService jwtService, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.pacienteRepository = pacienteRepository;
        this.auditoriaRepository = auditoriaRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public TokenResponseDTO registrar(RegistroPacienteDTO solicitud, String ip) {
        String correo = StringUtils.lowerCase(StringUtils.trim(solicitud.email()));
        if (usuarioRepository.findByUsername(correo).isPresent()) {
            throw new ReglaNegocioException("Ya existe una cuenta con ese correo. Inicia sesión.");
        }
        if (solicitud.fechaNacimiento().isBefore(LocalDate.now(clock).minusYears(EDAD_MAXIMA))) {
            throw new ReglaNegocioException("Revisa la fecha de nacimiento.");
        }

        Optional<Paciente> existente = pacienteRepository.findByDni(solicitud.dni());
        if (existente.isPresent() && existente.get().getUsuario() != null) {
            throw new ReglaNegocioException("Ese DNI ya tiene una cuenta en el portal. Inicia sesión.");
        }
        if (existente.isPresent() && !correo.equalsIgnoreCase(existente.get().getEmail())) {
            throw new ReglaNegocioException("Tu DNI ya está registrado en la clínica con otro correo. "
                    + "Acércate a recepción para actualizarlo.");
        }

        Usuario usuario = new Usuario(correo, passwordEncoder.encode(solicitud.password()), Rol.PACIENTE);
        Paciente paciente = existente.orElseGet(() -> nuevoPaciente(solicitud, correo));
        paciente.setUsuario(usuario);
        try {
            usuarioRepository.saveAndFlush(usuario);
            pacienteRepository.saveAndFlush(paciente);
        } catch (DataIntegrityViolationException ex) {
            // Otra persona se registró con el mismo correo o DNI al mismo tiempo (índices únicos).
            throw new ReglaNegocioException("Ya existe una cuenta con ese correo o DNI. Inicia sesión.");
        }

        String detalle = existente.isPresent() ? "Cuenta enlazada a paciente registrado por recepción"
                : "Autoregistro de paciente nuevo";
        auditoriaRepository.save(new Auditoria(usuario.getId(), "REGISTRO_PACIENTE", "paciente",
                paciente.getId(), detalle, ip));
        log.info("Paciente {} creó su cuenta (usuario {})", paciente.getId(), usuario.getId());

        String token = jwtService.generarToken(usuario.getUsername(), Rol.PACIENTE.name());
        return new TokenResponseDTO(token, "Bearer", jwtService.getVigenciaEnSegundos(),
                usuario.getUsername(), Rol.PACIENTE.name());
    }

    private static Paciente nuevoPaciente(RegistroPacienteDTO solicitud, String correo) {
        Paciente paciente = new Paciente(solicitud.dni(), Textos.nombrePropio(solicitud.nombres()),
                Textos.nombrePropio(solicitud.apellidos()), solicitud.fechaNacimiento(), solicitud.sexo(), correo);
        paciente.setTelefono(StringUtils.trimToNull(solicitud.telefono()));
        return paciente;
    }
}
