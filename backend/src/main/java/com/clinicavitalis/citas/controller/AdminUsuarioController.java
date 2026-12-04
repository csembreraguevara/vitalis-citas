package com.clinicavitalis.citas.controller;

import com.clinicavitalis.citas.dto.UsuarioDTOs.NuevaClave;
import com.clinicavitalis.citas.dto.UsuarioDTOs.NuevoUsuario;
import com.clinicavitalis.citas.dto.UsuarioDTOs.UsuarioAdmin;
import com.clinicavitalis.citas.service.UsuarioAdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Mantenimiento de usuarios: solo el administrador. */
@RestController
@RequestMapping("/api/admin/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUsuarioController {

    private final UsuarioAdminService usuarioAdminService;

    public AdminUsuarioController(UsuarioAdminService usuarioAdminService) {
        this.usuarioAdminService = usuarioAdminService;
    }

    @GetMapping
    public List<UsuarioAdmin> listar() {
        return usuarioAdminService.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioAdmin crear(@Valid @RequestBody NuevoUsuario solicitud, Authentication autenticacion) {
        return usuarioAdminService.crear(solicitud, autenticacion.getName());
    }

    @PatchMapping("/{id}/activar")
    public UsuarioAdmin activar(@PathVariable Long id, Authentication autenticacion) {
        return usuarioAdminService.activar(id, autenticacion.getName());
    }

    @PatchMapping("/{id}/desactivar")
    public UsuarioAdmin desactivar(@PathVariable Long id, Authentication autenticacion) {
        return usuarioAdminService.desactivar(id, autenticacion.getName());
    }

    @PatchMapping("/{id}/desbloquear")
    public UsuarioAdmin desbloquear(@PathVariable Long id, Authentication autenticacion) {
        return usuarioAdminService.desbloquear(id, autenticacion.getName());
    }

    @PutMapping("/{id}/clave")
    public UsuarioAdmin cambiarClave(@PathVariable Long id, @Valid @RequestBody NuevaClave solicitud,
                                     Authentication autenticacion) {
        return usuarioAdminService.cambiarClave(id, solicitud.password(), autenticacion.getName());
    }
}
