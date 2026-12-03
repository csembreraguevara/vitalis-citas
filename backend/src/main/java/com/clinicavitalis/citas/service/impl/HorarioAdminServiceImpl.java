package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.dto.HorarioDTO;
import com.clinicavitalis.citas.dto.HorarioRequestDTO;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.HorarioMedico;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.exception.RecursoNoEncontradoException;
import com.clinicavitalis.citas.exception.ReglaNegocioException;
import com.clinicavitalis.citas.repository.CitaRepository;
import com.clinicavitalis.citas.repository.HorarioMedicoRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.service.HorarioAdminService;
import com.google.common.collect.Range;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/**
 * Reglas del horario semanal de los médicos (RF007):
 * <ul>
 *   <li>RN13. La hora de fin es posterior a la de inicio y el bloque alcanza
 *       al menos para una cita de la especialidad.</li>
 *   <li>RN14. Los bloques de un mismo médico y día no se cruzan. Se usa
 *       {@link Range} de Google Guava: [inicio, fin) con el fin excluido, así
 *       08:00–13:00 y 13:00–17:00 son válidos porque solo se tocan.</li>
 *   <li>RN15. No se quita ni se recorta un bloque si deja fuera citas futuras vigentes.</li>
 * </ul>
 */
@Service
public class HorarioAdminServiceImpl implements HorarioAdminService {

    private static final Logger log = LoggerFactory.getLogger(HorarioAdminServiceImpl.class);
    private static final Locale ES_PE = Locale.forLanguageTag("es-PE");

    private final HorarioMedicoRepository horarioRepository;
    private final MedicoRepository medicoRepository;
    private final CitaRepository citaRepository;
    private final RegistroAuditoria auditoria;
    private final Clock clock;

    public HorarioAdminServiceImpl(HorarioMedicoRepository horarioRepository, MedicoRepository medicoRepository,
                                   CitaRepository citaRepository, RegistroAuditoria auditoria, Clock clock) {
        this.horarioRepository = horarioRepository;
        this.medicoRepository = medicoRepository;
        this.citaRepository = citaRepository;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<HorarioDTO> listar(Long idMedico) {
        buscarMedico(idMedico);
        return horarioRepository.findByMedicoIdAndActivoTrueOrderByDiaSemanaAscHoraInicioAsc(idMedico).stream()
                .map(HorarioDTO::de)
                .toList();
    }

    @Override
    @Transactional
    public HorarioDTO crear(Long idMedico, HorarioRequestDTO solicitud, String usuario) {
        Medico medico = buscarMedico(idMedico);
        validarBloque(medico, solicitud, null);

        HorarioMedico horario = new HorarioMedico(medico, DayOfWeek.of(solicitud.diaSemana()),
                solicitud.horaInicio(), solicitud.horaFin());
        horarioRepository.save(horario);

        auditoria.registrar(usuario, "CREAR_HORARIO", "horario_medico", horario.getId(),
                medico.getNombreCompleto() + ": " + describir(horario));
        log.info("Horario {} agregado al médico {} por {}", horario.getId(), idMedico, usuario);
        return HorarioDTO.de(horario);
    }

    @Override
    @Transactional
    public HorarioDTO actualizar(Long idHorario, HorarioRequestDTO solicitud, String usuario) {
        HorarioMedico horario = buscarHorario(idHorario);
        Medico medico = horario.getMedico();
        validarBloque(medico, solicitud, idHorario);

        // RN15: las citas que caían en el bloque anterior tienen que seguir cubiertas por el nuevo.
        Range<LocalTime> nuevo = Range.closedOpen(solicitud.horaInicio(), solicitud.horaFin());
        long fuera = citasFuturasEn(horario).stream()
                .filter(c -> c.getFecha().getDayOfWeek().getValue() != solicitud.diaSemana()
                        || !nuevo.contains(c.getHora()))
                .count();
        if (fuera > 0) {
            throw new ReglaNegocioException("El cambio deja fuera " + fuera
                    + " cita(s) ya reservada(s) en este bloque. Reprográmalas primero.");
        }

        String antes = describir(horario);
        horario.setDia(DayOfWeek.of(solicitud.diaSemana()));
        horario.setHoraInicio(solicitud.horaInicio());
        horario.setHoraFin(solicitud.horaFin());

        auditoria.registrar(usuario, "EDITAR_HORARIO", "horario_medico", idHorario,
                medico.getNombreCompleto() + ". Antes: " + antes + ". Ahora: " + describir(horario));
        log.info("Horario {} modificado por {}", idHorario, usuario);
        return HorarioDTO.de(horario);
    }

    @Override
    @Transactional
    public void eliminar(Long idHorario, String usuario) {
        HorarioMedico horario = buscarHorario(idHorario);
        int citas = citasFuturasEn(horario).size();
        if (citas > 0) {
            throw new ReglaNegocioException("No se puede quitar el bloque: tiene " + citas
                    + " cita(s) por atender. Cancélalas o reprográmalas primero.");
        }
        String detalle = horario.getMedico().getNombreCompleto() + ": " + describir(horario);
        horarioRepository.delete(horario);

        auditoria.registrar(usuario, "QUITAR_HORARIO", "horario_medico", idHorario, detalle);
        log.info("Horario {} eliminado por {}", idHorario, usuario);
    }

    /** RN13 y RN14. {@code idExcluido} es el bloque que se está editando (no choca consigo mismo). */
    private void validarBloque(Medico medico, HorarioRequestDTO solicitud, Long idExcluido) {
        LocalTime inicio = solicitud.horaInicio();
        LocalTime fin = solicitud.horaFin();
        if (!fin.isAfter(inicio)) {
            throw new ReglaNegocioException("La hora de fin debe ser posterior a la de inicio.");
        }
        int duracion = medico.getEspecialidad().getDuracionCitaMin();
        if (Duration.between(inicio, fin).toMinutes() < duracion) {
            throw new ReglaNegocioException("El bloque debe durar al menos " + duracion
                    + " minutos (una cita de " + medico.getEspecialidad().getNombre() + ").");
        }

        Range<LocalTime> nuevo = Range.closedOpen(inicio, fin);
        horarioRepository.findByMedicoIdAndDiaSemanaAndActivoTrueOrderByHoraInicioAsc(medico.getId(),
                        solicitud.diaSemana()).stream()
                .filter(otro -> !otro.getId().equals(idExcluido))
                .filter(otro -> seCruzan(nuevo, Range.closedOpen(otro.getHoraInicio(), otro.getHoraFin())))
                .findFirst()
                .ifPresent(otro -> {
                    throw new ReglaNegocioException("Se cruza con el bloque " + describir(otro) + ".");
                });
    }

    /** Dos rangos [a, b) se cruzan si comparten al menos un minuto (tocarse en el borde no cuenta). */
    static boolean seCruzan(Range<LocalTime> a, Range<LocalTime> b) {
        return a.isConnected(b) && !a.intersection(b).isEmpty();
    }

    /** Citas futuras vigentes del médico que caen dentro del bloque (mismo día de la semana y hora). */
    private List<Cita> citasFuturasEn(HorarioMedico horario) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        return citaRepository.futurasDelMedico(horario.getMedico().getId(), EspecialidadAdminServiceImpl.VIGENTES,
                        ahora.toLocalDate(), ahora.toLocalTime()).stream()
                .filter(c -> c.getFecha().getDayOfWeek() == horario.getDia() && horario.incluye(c.getHora()))
                .toList();
    }

    private Medico buscarMedico(Long id) {
        return medicoRepository.buscarConEspecialidad(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el médico " + id));
    }

    private HorarioMedico buscarHorario(Long id) {
        HorarioMedico horario = horarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el bloque de horario " + id));
        // Carga la especialidad del médico (la usa validarBloque) dentro de la transacción.
        buscarMedico(horario.getMedico().getId());
        return horario;
    }

    /** "lunes 08:00–13:00" */
    private static String describir(HorarioMedico horario) {
        return horario.getDia().getDisplayName(TextStyle.FULL, ES_PE) + " "
                + horario.getHoraInicio() + "–" + horario.getHoraFin();
    }
}
