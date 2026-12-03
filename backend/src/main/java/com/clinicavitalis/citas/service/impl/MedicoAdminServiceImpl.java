package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.dto.MedicoAdminDTO;
import com.clinicavitalis.citas.dto.MedicoRequestDTO;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.exception.RecursoNoEncontradoException;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.EspecialidadRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.service.MedicoAdminService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Reglas del mantenimiento de médicos (RF006):
 * <ul>
 *   <li>RN10. El CMP no se repite. Se guarda con 6 dígitos ("45218" -> "045218").</li>
 *   <li>RN11. Solo se asignan especialidades activas.</li>
 *   <li>RN12. Un médico con citas futuras vigentes no se da de baja ni cambia de
 *       especialidad: primero hay que cancelar o reprogramar esas citas.</li>
 * </ul>
 */
@Service
public class MedicoAdminServiceImpl implements MedicoAdminService {

    private static final Logger log = LoggerFactory.getLogger(MedicoAdminServiceImpl.class);
    static final int DIGITOS_CMP = 6;

    private final MedicoRepository medicoRepository;
    private final EspecialidadRepository especialidadRepository;
    private final CitaRepository citaRepository;
    private final RegistroAuditoria auditoria;
    private final Clock clock;

    public MedicoAdminServiceImpl(MedicoRepository medicoRepository, EspecialidadRepository especialidadRepository,
                                  CitaRepository citaRepository, RegistroAuditoria auditoria, Clock clock) {
        this.medicoRepository = medicoRepository;
        this.especialidadRepository = especialidadRepository;
        this.citaRepository = citaRepository;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MedicoAdminDTO> listar(Long idEspecialidad) {
        return medicoRepository.buscarTodos(idEspecialidad).stream().map(MedicoAdminDTO::de).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MedicoAdminDTO obtener(Long id) {
        return MedicoAdminDTO.de(buscar(id));
    }

    @Override
    @Transactional
    public MedicoAdminDTO crear(MedicoRequestDTO solicitud, String usuario) {
        String cmp = normalizarCmp(solicitud.cmp());
        exigirCmpLibre(cmp, null);
        Especialidad especialidad = especialidadActiva(solicitud.idEspecialidad());

        Medico medico = new Medico(especialidad, cmp, Textos.nombrePropio(solicitud.nombres()),
                Textos.nombrePropio(solicitud.apellidos()), consultorio(solicitud.consultorio()));
        copiarContacto(solicitud, medico);
        medicoRepository.save(medico);

        auditoria.registrar(usuario, "CREAR_MEDICO", "medico", medico.getId(),
                "CMP " + cmp + ", " + medico.getNombreCompleto() + ", " + especialidad.getNombre());
        log.info("Médico {} (CMP {}) registrado por {}", medico.getId(), cmp, usuario);
        return MedicoAdminDTO.de(medico);
    }

    @Override
    @Transactional
    public MedicoAdminDTO actualizar(Long id, MedicoRequestDTO solicitud, String usuario) {
        Medico medico = buscar(id);
        String cmp = normalizarCmp(solicitud.cmp());
        exigirCmpLibre(cmp, id);

        if (!medico.getEspecialidad().getId().equals(solicitud.idEspecialidad())) {
            Especialidad nueva = especialidadActiva(solicitud.idEspecialidad());
            exigirSinCitasFuturas(medico, "cambiarlo de especialidad");
            medico.setEspecialidad(nueva);
        }
        medico.setCmp(cmp);
        medico.setNombres(Textos.nombrePropio(solicitud.nombres()));
        medico.setApellidos(Textos.nombrePropio(solicitud.apellidos()));
        medico.setConsultorio(consultorio(solicitud.consultorio()));
        copiarContacto(solicitud, medico);

        auditoria.registrar(usuario, "EDITAR_MEDICO", "medico", id,
                "CMP " + cmp + ", " + medico.getNombreCompleto() + ", " + medico.getEspecialidad().getNombre());
        log.info("Médico {} modificado por {}", id, usuario);
        return MedicoAdminDTO.de(medico);
    }

    @Override
    @Transactional
    public MedicoAdminDTO darDeBaja(Long id, String usuario) {
        Medico medico = buscar(id);
        exigirSinCitasFuturas(medico, "darlo de baja");
        medico.setActivo(false);
        auditoria.registrar(usuario, "BAJA_MEDICO", "medico", id, medico.getNombreCompleto());
        log.info("Médico {} dado de baja por {}", id, usuario);
        return MedicoAdminDTO.de(medico);
    }

    @Override
    @Transactional
    public MedicoAdminDTO reactivar(Long id, String usuario) {
        Medico medico = buscar(id);
        if (!medico.getEspecialidad().isActivo()) {
            throw new ReglaNegocioException("La especialidad «" + medico.getEspecialidad().getNombre()
                    + "» está de baja. Reactívala o cambia al médico de especialidad.");
        }
        medico.setActivo(true);
        auditoria.registrar(usuario, "REACTIVAR_MEDICO", "medico", id, medico.getNombreCompleto());
        log.info("Médico {} reactivado por {}", id, usuario);
        return MedicoAdminDTO.de(medico);
    }

    private Medico buscar(Long id) {
        return medicoRepository.buscarConEspecialidad(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el médico " + id));
    }

    private Especialidad especialidadActiva(Long id) {
        Especialidad especialidad = especialidadRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la especialidad " + id));
        if (!especialidad.isActivo()) {
            throw new ReglaNegocioException("La especialidad «" + especialidad.getNombre() + "» está de baja.");
        }
        return especialidad;
    }

    /** RN10 */
    private void exigirCmpLibre(String cmp, Long idActual) {
        medicoRepository.findByCmp(cmp)
                .filter(otro -> !otro.getId().equals(idActual))
                .ifPresent(otro -> {
                    throw new ReglaNegocioException("El CMP " + cmp + " ya está registrado.");
                });
    }

    /** RN12 */
    private void exigirSinCitasFuturas(Medico medico, String accion) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        int citas = citaRepository.futurasDelMedico(medico.getId(), EspecialidadAdminServiceImpl.VIGENTES,
                ahora.toLocalDate(), ahora.toLocalTime()).size();
        if (citas > 0) {
            throw new ReglaNegocioException("No se puede " + accion + ": tiene " + citas
                    + " cita(s) por atender. Cancélalas o reprográmalas primero.");
        }
    }

    private static void copiarContacto(MedicoRequestDTO solicitud, Medico medico) {
        medico.setTelefono(StringUtils.trimToNull(solicitud.telefono()));
        medico.setEmail(StringUtils.lowerCase(StringUtils.trimToNull(solicitud.email())));
    }

    static String normalizarCmp(String cmp) {
        return StringUtils.leftPad(StringUtils.trim(cmp), DIGITOS_CMP, '0');
    }

    private static String consultorio(String texto) {
        return StringUtils.upperCase(StringUtils.deleteWhitespace(texto), Locale.ROOT);
    }
}
