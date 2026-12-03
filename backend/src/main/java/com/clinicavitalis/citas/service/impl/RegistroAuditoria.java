package com.clinicavitalis.citas.service.impl;

import com.clinicavitalis.citas.entity.Auditoria;
import com.clinicavitalis.citas.entity.Usuario;
import com.clinicavitalis.citas.repository.AuditoriaRepository;
import com.clinicavitalis.citas.repository.UsuarioRepository;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * Deja constancia en la tabla {@code auditoria} de los cambios que hace el
 * administrador en los catálogos (RF018). Se ejecuta dentro de la transacción
 * del servicio que lo llama: si la operación falla, tampoco queda el registro.
 */
@Component
public class RegistroAuditoria {

    static final int MAX_DETALLE = 500;

    private final AuditoriaRepository auditoriaRepository;
    private final UsuarioRepository usuarioRepository;

    public RegistroAuditoria(AuditoriaRepository auditoriaRepository, UsuarioRepository usuarioRepository) {
        this.auditoriaRepository = auditoriaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * @param username quien hizo el cambio (el "sub" del JWT)
     * @param accion   por ejemplo CREAR_MEDICO o BAJA_ESPECIALIDAD
     * @param entidad  tabla afectada
     * @param idEntidad fila afectada
     * @param detalle  resumen legible del cambio
     */
    public void registrar(String username, String accion, String entidad, Long idEntidad, String detalle) {
        Long idUsuario = usuarioRepository.findByUsername(username).map(Usuario::getId).orElse(null);
        auditoriaRepository.save(new Auditoria(idUsuario, accion, entidad, idEntidad,
                StringUtils.abbreviate(detalle, MAX_DETALLE), null));
    }
}
