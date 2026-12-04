package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.dto.CitaDTO;
import com.clinicavitalis.citas.dto.DashboardDTOs.CitasDelDia;
import com.clinicavitalis.citas.dto.DashboardDTOs.ConteoEspecialidad;
import com.clinicavitalis.citas.dto.DashboardDTOs.ConteoFechaEstado;
import com.clinicavitalis.citas.dto.DashboardDTOs.DashboardAdmin;
import com.clinicavitalis.citas.dto.DashboardDTOs.OcupacionEspecialidad;
import com.clinicavitalis.citas.dto.DashboardDTOs.ResumenDia;
import com.clinicavitalis.citas.entity.CanalCita;
import com.clinicavitalis.citas.entity.Cita;
import com.clinicavitalis.citas.entity.EstadoCita;
import com.clinicavitalis.citas.entity.Medico;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.exception.RecursoNoEncontradoException;
import com.clinicavitalis.citas.repository.AgendaRepository;
import com.clinicavitalis.citas.repository.DashboardRepository;
import com.clinicavitalis.citas.repository.MedicoRepository;
import com.clinicavitalis.citas.service.DashboardService;
import com.clinicavitalis.citas.service.DisponibilidadService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Calcula los indicadores del dashboard a partir de consultas agregadas. Las fórmulas son las de la tabla de
 * indicadores del informe:
 * <ul>
 *   <li>Inasistencia (OE4) = NO_ASISTIO / (ATENDIDA + NO_ASISTIO) de los últimos 30 días.</li>
 *   <li>Canal digital (OE1) = citas del portal / citas del periodo (sin las reservas expiradas).</li>
 *   <li>Ocupación = citas que ocupan turno / turnos que ofrecen los horarios de los médicos activos en la semana.</li>
 * </ul>
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    static final int DIAS_ATRAS = 27;
    static final int DIAS_ADELANTE = 6;
    static final int DIAS_INDICADORES = 30;
    private static final Set<EstadoCita> ACTIVAS = EnumSet.of(EstadoCita.PENDIENTE, EstadoCita.CONFIRMADA,
            EstadoCita.ATENDIDA, EstadoCita.NO_ASISTIO);
    private static final Set<EstadoCita> POR_ATENDER = EnumSet.of(EstadoCita.PENDIENTE, EstadoCita.CONFIRMADA);

    private final DashboardRepository dashboardRepository;
    private final AgendaRepository agendaRepository;
    private final MedicoRepository medicoRepository;
    private final DisponibilidadService disponibilidadService;
    private final Clock clock;

    public DashboardServiceImpl(DashboardRepository dashboardRepository, AgendaRepository agendaRepository,
                                MedicoRepository medicoRepository, DisponibilidadService disponibilidadService,
                                Clock clock) {
        this.dashboardRepository = dashboardRepository;
        this.agendaRepository = agendaRepository;
        this.medicoRepository = medicoRepository;
        this.disponibilidadService = disponibilidadService;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardAdmin administrador() {
        LocalDate hoy = LocalDate.now(clock);

        // Serie del gráfico: 4 semanas atrás y la semana que viene.
        Map<LocalDate, long[]> dias = new TreeMap<>();
        for (LocalDate f = hoy.minusDays(DIAS_ATRAS); !f.isAfter(hoy.plusDays(DIAS_ADELANTE)); f = f.plusDays(1)) {
            dias.put(f, new long[4]);
        }
        for (ConteoFechaEstado c : dashboardRepository.contarPorFechaYEstado(hoy.minusDays(DIAS_ATRAS), hoy.plusDays(DIAS_ADELANTE))) {
            long[] v = dias.get(c.fecha());
            switch (c.estado()) {
                case PENDIENTE, CONFIRMADA -> v[0] += c.cantidad();
                case ATENDIDA -> v[1] += c.cantidad();
                case NO_ASISTIO -> v[2] += c.cantidad();
                case CANCELADA -> v[3] += c.cantidad();
                default -> { }
            }
        }
        List<CitasDelDia> serie = dias.entrySet().stream()
                .map(e -> new CitasDelDia(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[3]))
                .toList();

        // Indicadores de los últimos 30 días (hasta hoy).
        LocalDate desde30 = hoy.minusDays(DIAS_INDICADORES - 1L);
        long atendidas = 0, noAsistio = 0, canceladas = 0;
        for (ConteoFechaEstado c : dashboardRepository.contarPorFechaYEstado(desde30, hoy)) {
            switch (c.estado()) {
                case ATENDIDA -> atendidas += c.cantidad();
                case NO_ASISTIO -> noAsistio += c.cantidad();
                case CANCELADA -> canceladas += c.cantidad();
                default -> { }
            }
        }
        long portal = 0, totalCanal = 0;
        for (var c : dashboardRepository.contarPorCanal(desde30, hoy)) {
            totalCanal += c.cantidad();
            if (c.canal() == CanalCita.PORTAL) {
                portal += c.cantidad();
            }
        }

        // Ocupación de la semana actual (lunes a domingo) por especialidad.
        LocalDate lunes = hoy.with(DayOfWeek.MONDAY);
        Map<String, Long> turnos = new HashMap<>();
        for (Medico medico : medicoRepository.buscarActivos(null)) {
            long n = Stream.iterate(lunes, f -> f.plusDays(1)).limit(7)
                    .mapToLong(f -> disponibilidadService.turnosDelDia(medico, f).size()).sum();
            turnos.merge(medico.getEspecialidad().getNombre(), n, Long::sum);
        }
        Map<String, Long> citas = new HashMap<>();
        for (ConteoEspecialidad c : dashboardRepository.contarPorEspecialidad(lunes, lunes.plusDays(6))) {
            citas.put(c.especialidad(), c.cantidad());
        }
        List<OcupacionEspecialidad> ocupacion = turnos.entrySet().stream()
                .map(e -> new OcupacionEspecialidad(e.getKey(), citas.getOrDefault(e.getKey(), 0L), e.getValue(),
                        porcentaje(citas.getOrDefault(e.getKey(), 0L), e.getValue())))
                .sorted(Comparator.comparingDouble(OcupacionEspecialidad::porcentaje).reversed())
                .toList();
        long citasSemana = ocupacion.stream().mapToLong(OcupacionEspecialidad::citas).sum();
        long turnosSemana = ocupacion.stream().mapToLong(OcupacionEspecialidad::turnos).sum();

        List<Cita> deHoy = agendaRepository.citasDelDia(hoy, null).stream()
                .filter(c -> ACTIVAS.contains(c.getEstado())).toList();
        LocalTime ahora = LocalTime.now(clock);
        List<CitaDTO> proximas = deHoy.stream()
                .filter(c -> POR_ATENDER.contains(c.getEstado()) && !c.getHora().isBefore(ahora.minusMinutes(30)))
                .sorted(Comparator.comparing(Cita::getHora)).limit(6).map(CitaDTO::de).toList();

        return new DashboardAdmin(hoy, deHoy.size(),
                deHoy.stream().filter(c -> POR_ATENDER.contains(c.getEstado())).count(),
                porcentaje(citasSemana, turnosSemana), porcentaje(noAsistio, atendidas + noAsistio),
                porcentaje(portal, totalCanal), canceladas, dashboardRepository.contarPacientes(),
                dashboardRepository.contarCuentasPortal(), serie, ocupacion, proximas);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumenDia resumenDelDia(String username, Rol rol) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        Long idMedico = null;
        String alcance = "Todos los médicos";
        if (rol == Rol.MEDICO) {
            Medico medico = agendaRepository.medicoDeUsuario(username)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Tu cuenta no está asociada a un médico."));
            idMedico = medico.getId();
            alcance = medico.getNombres() + " " + medico.getApellidos();
        }
        List<Cita> citas = agendaRepository.citasDelDia(ahora.toLocalDate(), idMedico).stream()
                .filter(c -> ACTIVAS.contains(c.getEstado()))
                .sorted(Comparator.comparing(Cita::getHora)).toList();
        List<Cita> pendientes = citas.stream().filter(c -> POR_ATENDER.contains(c.getEstado())).toList();
        CitaDTO siguiente = pendientes.stream()
                .filter(c -> !c.getHora().isBefore(ahora.toLocalTime().minusMinutes(30)))
                .findFirst().map(CitaDTO::de).orElse(null);
        return new ResumenDia(ahora.toLocalDate(), alcance, citas.size(),
                citas.stream().filter(c -> c.getEstado() == EstadoCita.ATENDIDA).count(), pendientes.size(),
                citas.stream().filter(c -> c.getEstado() == EstadoCita.NO_ASISTIO).count(), siguiente,
                pendientes.stream().limit(8).map(CitaDTO::de).toList());
    }

    /** Porcentaje con un decimal; 0 si no hay base. */
    static double porcentaje(long parte, long total) {
        return total == 0 ? 0 : Math.round(1000.0 * parte / total) / 10.0;
    }
}
