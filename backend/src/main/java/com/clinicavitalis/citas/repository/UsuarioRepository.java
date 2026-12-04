package com.clinicavitalis.citas.repository;

import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** DAO de la tabla {@code usuario}. */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsername(String username);

    /** RN21: el usuario no se repite, sin importar mayúsculas. */
    Optional<Usuario> findByUsernameIgnoreCase(String username);

    List<Usuario> findAllByOrderByRolAscUsernameAsc();

    /** RN24: siempre debe quedar al menos un administrador activo. */
    long countByRolAndActivoTrue(Rol rol);
}
