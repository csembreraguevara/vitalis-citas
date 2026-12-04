package com.clinicavitalis.citas.dto;

import com.clinicavitalis.citas.entity.CanalCita;
import com.clinicavitalis.citas.entity.EstadoCita;

import java.time.LocalDate;
import java.util.List;

/** DTO del dashboard (indicadores OE1 a OE5 del informe). Se agrupan en un archivo porque son pequeños y van juntos. */
public final class DashboardDTOs {

    private DashboardDTOs() {
    }

    /** Fila agregada de una consulta JPQL: cuántas citas hay en una fecha con un estado. */
    public record ConteoFechaEstado(LocalDate fecha, EstadoCita estado, long cantidad) {
    }

    /** Fila agregada: cuántas citas entraron por cada canal. */
    public record ConteoCanal(CanalCita canal, long cantidad) {
    }

    /** Fila agregada: citas que ocupan turno por especialidad en un periodo. */
    public record ConteoEspecialidad(String especialidad, long cantidad) {
    }

    /** Un día del gráfico de citas. */
    public record CitasDelDia(LocalDate fecha, long programadas, long atendidas, long noAsistio, long canceladas) {
    }

    /** Ocupación de una especialidad: citas sobre turnos ofrecidos. */
    public record OcupacionEspecialidad(String especialidad, long citas, long turnos, double porcentaje) {
    }

    /**
     * Indicadores del administrador.
     *
     * @param citasHoy          citas activas de hoy
     * @param porAtenderHoy     citas de hoy aún confirmadas o pendientes
     * @param ocupacionSemana   % de turnos ocupados en la semana actual (lunes a domingo)
     * @param tasaInasistencia  % de NO_ASISTIO sobre las citas ya resueltas de los últimos 30 días (OE4)
     * @param porcentajePortal  % de citas reservadas por el portal en los últimos 30 días (OE1)
     * @param canceladas30      citas canceladas en los últimos 30 días
     * @param pacientes         pacientes registrados
     * @param cuentasPortal     pacientes con cuenta en el portal
     */
    public record DashboardAdmin(LocalDate hoy, long citasHoy, long porAtenderHoy, double ocupacionSemana,
                                 double tasaInasistencia, double porcentajePortal, long canceladas30,
                                 long pacientes, long cuentasPortal, List<CitasDelDia> serie,
                                 List<OcupacionEspecialidad> ocupacion, List<CitaDTO> proximasHoy) {
    }

    /** Resumen del día para recepción (todas las citas) o para el médico (solo las suyas). */
    public record ResumenDia(LocalDate fecha, String alcance, long total, long atendidas, long porAtender,
                             long noAsistio, CitaDTO siguiente, List<CitaDTO> proximas) {
    }
}
