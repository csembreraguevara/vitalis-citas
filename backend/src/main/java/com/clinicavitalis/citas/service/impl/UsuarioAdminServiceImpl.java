package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.dto.UsuarioDTOs.NuevoUsuario;
import com.clinicavitalis.citas.dto.UsuarioDTOs.UsuarioAdmin;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.entity.Paciente;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.entity.Usuario;
import com.clinicavitalis.citas.exception.RecursoNoEncontradoException;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.repository.PacienteRepository;
import com.clinicavitalis.citas.repository.UsuarioRepository;
import com.clinicavitalis.citas.service.UsuarioAdminService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mantenimiento de usuarios:
 * <ul>
 *   <li>RN21: el usuario no se repite, sin importar mayúsculas.</li>
 *   <li>RN22: aquí solo se crean cuentas del personal; una cuenta de médico se enlaza a un médico activo
 *       que aún no tenga cuenta (un médico, una cuenta).</li>
 *   <li>RN23: el administrador no puede desactivar su propia cuenta.</li>
 *   <li>RN24: siempre queda al menos un administrador activo.</li>
 * </ul>
 * Cada cambio queda en la auditoría. La contraseña solo se guarda como hash BCrypt.
 */
@Service
public class UsuarioAdminServiceImpl implements UsuarioAdminService {

    private final UsuarioRepository usuarioRepository;
    private final MedicoRepository medicoRepository;
    private final PacienteRepository pacienteRepository;
    private final PasswordEncoder passwordEncoder;
    private final RegistroAuditoria auditoria;
    private final Clock clock;

    public UsuarioAdminServiceImpl(UsuarioRepository usuarioRepository, MedicoRepository medicoRepository,
                                   PacienteRepository pacienteRepository, PasswordEncoder passwordEncoder,
                                   RegistroAuditoria auditoria, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.medicoRepository = medicoRepository;
        this.pacienteRepository = pacienteRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsuarioAdmin> listar() {
        Map<Long, String> vinculos = new HashMap<>();
        for (Medico m : medicoRepository.findAll()) {
            if (m.getUsuario() != null) {
                vinculos.put(m.getUsuario().getId(), "Médico: " + m.getNombres() + " " + m.getApellidos());
            }
        }
        for (Paciente p : pacienteRepository.findAll()) {
            if (p.getUsuario() != null) {
                vinculos.put(p.getUsuario().getId(), "Paciente: " + p.getNombres() + " " + p.getApellidos());
            }
        }
        LocalDateTime ahora = LocalDateTime.now(clock);
        return usuarioRepository.findAllByOrderByRolAscUsernameAsc().stream()
                .map(u -> dto(u, vinculos.get(u.getId()), ahora)).toList();
    }

    @Override
    @Transactional
    public UsuarioAdmin crear(NuevoUsuario solicitud, String admin) {
        String username = StringUtils.trim(solicitud.username());
        if (solicitud.rol() == Rol.PACIENTE) {
            throw new ReglaNegocioException("Los pacientes crean su cuenta en el portal o los registra recepción.");
        }
        if (usuarioRepository.findByUsernameIgnoreCase(username).isPresent()) {
            throw new ReglaNegocioException("Ya existe el usuario " + username + ".");
        }
        Medico medico = null;
        if (solicitud.rol() == Rol.MEDICO) {
            if (solicitud.idMedico() == null) {
                throw new ReglaNegocioException("Elige el médico al que pertenece la cuenta.");
            }
            medico = medicoRepository.findById(solicitud.idMedico())
                    .filter(Medico::isActivo)
                    .orElseThrow(() -> new ReglaNegocioException("El médico no existe o está dado de baja."));
            if (medico.getUsuario() != null) {
                throw new ReglaNegocioException("Ese médico ya tiene la cuenta " + medico.getUsuario().getUsername() + ".");
            }
        } else if (solicitud.idMedico() != null) {
            throw new ReglaNegocioException("Solo las cuentas de médico se enlazan a un médico.");
        }

        Usuario usuario = new Usuario(username, passwordEncoder.encode(solicitud.password()), solicitud.rol());
        try {
            usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException ex) {
            throw new ReglaNegocioException("Ya existe el usuario " + username + ".");
        }
        String vinculo = null;
        if (medico != null) {
            medico.setUsuario(usuario);
            vinculo = "Médico: " + medico.getNombres() + " " + medico.getApellidos();
        }
        auditoria.registrar(admin, "CREAR_USUARIO", "usuario", usuario.getId(),
                "Cuenta " + username + " con rol " + solicitud.rol() + (vinculo != null ? " (" + vinculo + ")" : ""));
        return dto(usuario, vinculo, LocalDateTime.now(clock));
    }

    @Override
    @Transactional
    public UsuarioAdmin activar(Long id, String admin) {
        Usuario usuario = buscar(id);
        usuario.setActivo(true);
        auditoria.registrar(admin, "ACTIVAR_USUARIO", "usuario", id, "Cuenta " + usuario.getUsername() + " activada");
        return dto(usuario, null, LocalDateTime.now(clock));
    }

    @Override
    @Transactional
    public UsuarioAdmin desactivar(Long id, String admin) {
        Usuario usuario = buscar(id);
        if (usuario.getUsername().equalsIgnoreCase(admin)) {
            throw new ReglaNegocioException("No puedes desactivar tu propia cuenta.");
        }
        if (usuario.getRol() == Rol.ADMIN && usuario.isActivo() && usuarioRepository.countByRolAndActivoTrue(Rol.ADMIN) <= 1) {
            throw new ReglaNegocioException("Debe quedar al menos un administrador activo.");
        }
        usuario.setActivo(false);
        auditoria.registrar(admin, "DESACTIVAR_USUARIO", "usuario", id, "Cuenta " + usuario.getUsername() + " desactivada");
        return dto(usuario, null, LocalDateTime.now(clock));
    }

    @Override
    @Transactional
    public UsuarioAdmin desbloquear(Long id, String admin) {
        Usuario usuario = buscar(id);
        usuario.desbloquear();
        auditoria.registrar(admin, "DESBLOQUEAR_USUARIO", "usuario", id, "Cuenta " + usuario.getUsername() + " desbloqueada");
        return dto(usuario, null, LocalDateTime.now(clock));
    }

    @Override
    @Transactional
    public UsuarioAdmin cambiarClave(Long id, String nuevaClave, String admin) {
        Usuario usuario = buscar(id);
        usuario.cambiarClave(passwordEncoder.encode(nuevaClave));
        // La auditoría nunca guarda la contraseña, solo el hecho.
        auditoria.registrar(admin, "CAMBIAR_CLAVE", "usuario", id, "Nueva contraseña para " + usuario.getUsername());
        return dto(usuario, null, LocalDateTime.now(clock));
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }

    private static UsuarioAdmin dto(Usuario u, String vinculo, LocalDateTime ahora) {
        return new UsuarioAdmin(u.getId(), u.getUsername(), u.getRol(), u.isActivo(), u.estaBloqueado(ahora),
                u.getUltimoAcceso(), vinculo);
    }
}
