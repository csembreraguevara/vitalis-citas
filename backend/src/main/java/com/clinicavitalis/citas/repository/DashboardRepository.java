package com.clinicavitalis.citas.repository;

import com.clinicavitalis.citas.dto.DashboardDTOs.ConteoCanal;
import com.clinicavitalis.citas.dto.DashboardDTOs.ConteoEspecialidad;
import com.clinicavitalis.citas.dto.DashboardDTOs.ConteoFechaEstado;
import com.clinicavitalis.citas.entity.Cita;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/** Consultas agregadas (JPQL con constructor de DTO) para los indicadores del dashboard. Solo lectura. */
public interface DashboardRepository extends Repository<Cita, Long> {

    @Query("""
            select new com.clinicavitalis.citas.dto.DashboardDTOs$ConteoFechaEstado(c.fecha, c.estado, count(c))
            from Cita c
            where c.fecha between :desde and :hasta
              and c.estado <> com.clinicavitalis.citas.entity.EstadoCita.EXPIRADA
            group by c.fecha, c.estado
            """)
    List<ConteoFechaEstado> contarPorFechaYEstado(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("""
            select new com.clinicavitalis.citas.dto.DashboardDTOs$ConteoCanal(c.canal, count(c))
            from Cita c
            where c.fecha between :desde and :hasta
              and c.estado <> com.clinicavitalis.citas.entity.EstadoCita.EXPIRADA
            group by c.canal
            """)
    List<ConteoCanal> contarPorCanal(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    /** Citas que ocupan turno (no canceladas ni expiradas) por especialidad. */
    @Query("""
            select new com.clinicavitalis.citas.dto.DashboardDTOs$ConteoEspecialidad(e.nombre, count(c))
            from Cita c join c.medico m join m.especialidad e
            where c.fecha between :desde and :hasta
              and c.estado not in (com.clinicavitalis.citas.entity.EstadoCita.CANCELADA,
                                   com.clinicavitalis.citas.entity.EstadoCita.EXPIRADA)
            group by e.nombre
            """)
    List<ConteoEspecialidad> contarPorEspecialidad(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("select count(p) from Paciente p")
    long contarPacientes();

    @Query("select count(p) from Paciente p where p.usuario is not null")
    long contarCuentasPortal();
}
