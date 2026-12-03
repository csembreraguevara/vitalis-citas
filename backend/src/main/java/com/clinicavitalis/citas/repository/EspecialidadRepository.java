package com.clinicavitalis.citas.repository;

import com.clinicavitalis.citas.entity.Especialidad;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** DAO de la tabla {@code especialidad}. */
public interface EspecialidadRepository extends JpaRepository<Especialidad, Long> {

    List<Especialidad> findByActivoTrueOrderByNombreAsc();

    /** Todas, activas e inactivas, para el mantenimiento (RF005). */
    List<Especialidad> findAllByOrderByNombreAsc();

    /** Para no repetir nombres sin importar mayúsculas ("Pediatría" = "pediatría"). */
    Optional<Especialidad> findByNombreIgnoreCase(String nombre);
}
