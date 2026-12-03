package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.dto.EspecialidadAdminDTO;
import com.clinicavitalis.citas.dto.EspecialidadRequestDTO;
import com.clinicavitalis.citas.entity.Especialidad;
import com.clinicavitalis.citas.entity.EstadoCita;
import com.clinicavitalis.citas.exception.RecursoNoEncontradoException;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.EspecialidadRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.service.EspecialidadAdminService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reglas del mantenimiento de especialidades (RF005):
 * <ul>
 *   <li>RN07. El nombre no se repite, sin importar mayúsculas ni espacios.</li>
 *   <li>RN08. La duración de la cita no cambia si hay citas futuras vigentes,
 *       porque esas citas se reservaron con la cuadrícula de turnos anterior.</li>
 *   <li>RN09. No se da de baja una especialidad que todavía tiene médicos activos.</li>
 * </ul>
 */
@Service
public class EspecialidadAdminServiceImpl implements EspecialidadAdminService {

    private static final Logger log = LoggerFactory.getLogger(EspecialidadAdminServiceImpl.class);
    static final Set<EstadoCita> VIGENTES = EnumSet.of(EstadoCita.PENDIENTE, EstadoCita.CONFIRMADA);

    private final EspecialidadRepository especialidadRepository;
    private final MedicoRepository medicoRepository;
    private final CitaRepository citaRepository;
    private final RegistroAuditoria auditoria;
    private final Clock clock;

    public EspecialidadAdminServiceImpl(EspecialidadRepository especialidadRepository,
                                        MedicoRepository medicoRepository, CitaRepository citaRepository,
                                        RegistroAuditoria auditoria, Clock clock) {
        this.especialidadRepository = especialidadRepository;
        this.medicoRepository = medicoRepository;
        this.citaRepository = citaRepository;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EspecialidadAdminDTO> listar() {
        Map<Long, Long> medicosPorEspecialidad = medicoRepository.contarActivosPorEspecialidad().stream()
                .collect(Collectors.toMap(fila -> (Long) fila[0], fila -> (Long) fila[1]));
        return especialidadRepository.findAllByOrderByNombreAsc().stream()
                .map(e -> EspecialidadAdminDTO.de(e, medicosPorEspecialidad.getOrDefault(e.getId(), 0L)))
                .toList();
    }

    @Override
    @Transactional
    public EspecialidadAdminDTO crear(EspecialidadRequestDTO solicitud, String usuario) {
        String nombre = Textos.oracion(solicitud.nombre());
        exigirNombreLibre(nombre, null);

        Especialidad especialidad = new Especialidad(nombre, Textos.limpio(solicitud.descripcion()),
                solicitud.duracionCitaMin());
        especialidadRepository.save(especialidad);

        auditoria.registrar(usuario, "CREAR_ESPECIALIDAD", "especialidad", especialidad.getId(), nombre);
        log.info("Especialidad {} ({}) creada por {}", especialidad.getId(), nombre, usuario);
        return EspecialidadAdminDTO.de(especialidad, 0);
    }

    @Override
    @Transactional
    public EspecialidadAdminDTO actualizar(Long id, EspecialidadRequestDTO solicitud, String usuario) {
        Especialidad especialidad = buscar(id);
        String nombre = Textos.oracion(solicitud.nombre());
        exigirNombreLibre(nombre, id);

        if (especialidad.getDuracionCitaMin() != solicitud.duracionCitaMin()) {
            long futuras = citasFuturas(id);
            if (futuras > 0) {
                throw new ReglaNegocioException("No se puede cambiar la duración: la especialidad tiene "
                        + futuras + " cita(s) por atender con la duración actual.");
            }
        }

        String antes = especialidad.getNombre() + ", " + especialidad.getDuracionCitaMin() + " min";
        especialidad.setNombre(nombre);
        especialidad.setDescripcion(Textos.limpio(solicitud.descripcion()));
        especialidad.setDuracionCitaMin(solicitud.duracionCitaMin());

        auditoria.registrar(usuario, "EDITAR_ESPECIALIDAD", "especialidad", id,
                "Antes: " + antes + ". Ahora: " + nombre + ", " + solicitud.duracionCitaMin() + " min");
        log.info("Especialidad {} modificada por {}", id, usuario);
        return EspecialidadAdminDTO.de(especialidad, medicoRepository.countByEspecialidadIdAndActivoTrue(id));
    }

    @Override
    @Transactional
    public EspecialidadAdminDTO darDeBaja(Long id, String usuario) {
        Especialidad especialidad = buscar(id);
        long medicos = medicoRepository.countByEspecialidadIdAndActivoTrue(id);
        if (medicos > 0) {
            throw new ReglaNegocioException("La especialidad tiene " + medicos
                    + " médico(s) activo(s). Primero dalos de baja o cámbialos de especialidad.");
        }
        especialidad.setActivo(false);
        auditoria.registrar(usuario, "BAJA_ESPECIALIDAD", "especialidad", id, especialidad.getNombre());
        log.info("Especialidad {} dada de baja por {}", id, usuario);
        return EspecialidadAdminDTO.de(especialidad, 0);
    }

    @Override
    @Transactional
    public EspecialidadAdminDTO reactivar(Long id, String usuario) {
        Especialidad especialidad = buscar(id);
        especialidad.setActivo(true);
        auditoria.registrar(usuario, "REACTIVAR_ESPECIALIDAD", "especialidad", id, especialidad.getNombre());
        log.info("Especialidad {} reactivada por {}", id, usuario);
        return EspecialidadAdminDTO.de(especialidad, medicoRepository.countByEspecialidadIdAndActivoTrue(id));
    }

    private Especialidad buscar(Long id) {
        return especialidadRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la especialidad " + id));
    }

    /** RN07: el nombre ya existe en otra especialidad (la misma se puede renombrar a sí misma). */
    private void exigirNombreLibre(String nombre, Long idActual) {
        especialidadRepository.findByNombreIgnoreCase(nombre)
                .filter(otra -> !otra.getId().equals(idActual))
                .ifPresent(otra -> {
                    throw new ReglaNegocioException("Ya existe la especialidad «" + otra.getNombre() + "».");
                });
    }

    private long citasFuturas(Long idEspecialidad) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        return citaRepository.contarFuturasDeEspecialidad(idEspecialidad, VIGENTES,
                ahora.toLocalDate(), ahora.toLocalTime());
    }
}
