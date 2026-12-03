package com.clinicavitalis.citas.controller;

import com.clinicavitalis.citas.dto.EspecialidadAdminDTO;
import com.clinicavitalis.citas.dto.EspecialidadRequestDTO;
import com.clinicavitalis.citas.service.EspecialidadAdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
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

/**
 * Mantenimiento de especialidades, solo para el administrador (RF005).
 * <pre>
 * GET    /api/admin/especialidades              lista todas (activas e inactivas)
 * POST   /api/admin/especialidades              crea          201
 * PUT    /api/admin/especialidades/{id}         modifica      200
 * DELETE /api/admin/especialidades/{id}         baja lógica   200
 * PATCH  /api/admin/especialidades/{id}/reactivar               200
 * </pre>
 */
@RestController
@RequestMapping("/api/admin/especialidades")
@PreAuthorize("hasRole('ADMIN')")
public class AdminEspecialidadController {

    private final EspecialidadAdminService service;

    public AdminEspecialidadController(EspecialidadAdminService service) {
        this.service = service;
    }

    @GetMapping
    public List<EspecialidadAdminDTO> listar() {
        return service.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EspecialidadAdminDTO crear(@Valid @RequestBody EspecialidadRequestDTO solicitud,
                                      Authentication autenticacion) {
        return service.crear(solicitud, autenticacion.getName());
    }

    @PutMapping("/{id}")
    public EspecialidadAdminDTO actualizar(@PathVariable Long id, @Valid @RequestBody EspecialidadRequestDTO solicitud,
                                           Authentication autenticacion) {
        return service.actualizar(id, solicitud, autenticacion.getName());
    }

    @DeleteMapping("/{id}")
    public EspecialidadAdminDTO darDeBaja(@PathVariable Long id, Authentication autenticacion) {
        return service.darDeBaja(id, autenticacion.getName());
    }

    @PatchMapping("/{id}/reactivar")
    public EspecialidadAdminDTO reactivar(@PathVariable Long id, Authentication autenticacion) {
        return service.reactivar(id, autenticacion.getName());
    }
}
