package com.clinicavitalis.citas.repository;

import com.clinicavitalis.citas.entity.EstadoNotificacion;
import com.clinicavitalis.citas.entity.Notificacion;
import com.clinicavitalis.citas.entity.TipoNotificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/** DAO de la tabla {@code notificacion} (RF014, RF015). */
public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    /** Notificaciones que ya deben enviarse, con su cita y paciente para armar el mensaje. */
    @Query("""
            select n from Notificacion n
            join fetch n.cita c join fetch c.paciente join fetch c.medico
            where n.estado = :estado and n.fechaProgramada <= :ahora
            order by n.fechaProgramada
            """)
    List<Notificacion> pendientesHasta(@Param("estado") EstadoNotificacion estado, @Param("ahora") LocalDateTime ahora);

    /** Anula los avisos aún no enviados de un tipo (por ejemplo, el recordatorio de una cita cancelada). */
    @Modifying
    @Query("""
            delete from Notificacion n
            where n.cita.id = :idCita and n.tipo = :tipo
              and n.estado = com.clinicavitalis.citas.entity.EstadoNotificacion.PENDIENTE
            """)
    int anularPendientes(@Param("idCita") Long idCita, @Param("tipo") TipoNotificacion tipo);

    List<Notificacion> findByCitaIdOrderByFechaProgramada(Long idCita);
}
