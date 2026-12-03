package com.clinicavitalis.citas.controller;

import com.clinicavitalis.citas.dto.HorarioDTO;
import com.clinicavitalis.citas.dto.HorarioRequestDTO;
import com.clinicavitalis.citas.dto.MedicoAdminDTO;
import com.clinicavitalis.citas.dto.MedicoRequestDTO;
import com.clinicavitalis.citas.service.HorarioAdminService;
import com.clinicavitalis.citas.service.MedicoAdminService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Mantenimiento de médicos y de su horario semanal, solo para el administrador (RF006, RF007).
 * <pre>
 * GET    /api/admin/medicos?especialidadId=1     lista (filtro opcional)
 * GET    /api/admin/medicos/{id}
 * POST   /api/admin/medicos                      201
 * PUT    /api/admin/medicos/{id}
 * DELETE /api/admin/medicos/{id}                 baja lógica
 * PATCH  /api/admin/medicos/{id}/reactivar
 * GET    /api/admin/medicos/{id}/horarios
 * POST   /api/admin/medicos/{id}/horarios        201
 * PUT    /api/admin/horarios/{idHorario}
 * DELETE /api/admin/horarios/{idHorario}         204
 * </pre>
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminMedicoController {

    private final MedicoAdminService medicoService;
    private final HorarioAdminService horarioService;

    public AdminMedicoController(MedicoAdminService medicoService, HorarioAdminService horarioService) {
        this.medicoService = medicoService;
        this.horarioService = horarioService;
    }

    @GetMapping("/medicos")
    public List<MedicoAdminDTO> listar(@RequestParam(required = false) Long especialidadId) {
        return medicoService.listar(especialidadId);
    }

    @GetMapping("/medicos/{id}")
    public MedicoAdminDTO obtener(@PathVariable Long id) {
        return medicoService.obtener(id);
    }

    @PostMapping("/medicos")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicoAdminDTO crear(@Valid @RequestBody MedicoRequestDTO solicitud, Authentication autenticacion) {
        return medicoService.crear(solicitud, autenticacion.getName());
    }

    @PutMapping("/medicos/{id}")
    public MedicoAdminDTO actualizar(@PathVariable Long id, @Valid @RequestBody MedicoRequestDTO solicitud,
                                     Authentication autenticacion) {
        return medicoService.actualizar(id, solicitud, autenticacion.getName());
    }

    @DeleteMapping("/medicos/{id}")
    public MedicoAdminDTO darDeBaja(@PathVariable Long id, Authentication autenticacion) {
        return medicoService.darDeBaja(id, autenticacion.getName());
    }

    @PatchMapping("/medicos/{id}/reactivar")
    public MedicoAdminDTO reactivar(@PathVariable Long id, Authentication autenticacion) {
        return medicoService.reactivar(id, autenticacion.getName());
    }

    @GetMapping("/medicos/{id}/horarios")
    public List<HorarioDTO> horarios(@PathVariable Long id) {
        return horarioService.listar(id);
    }

    @PostMapping("/medicos/{id}/horarios")
    @ResponseStatus(HttpStatus.CREATED)
    public HorarioDTO agregarHorario(@PathVariable Long id, @Valid @RequestBody HorarioRequestDTO solicitud,
                                     Authentication autenticacion) {
        return horarioService.crear(id, solicitud, autenticacion.getName());
    }

    @PutMapping("/horarios/{idHorario}")
    public HorarioDTO actualizarHorario(@PathVariable Long idHorario, @Valid @RequestBody HorarioRequestDTO solicitud,
                                        Authentication autenticacion) {
        return horarioService.actualizar(idHorario, solicitud, autenticacion.getName());
    }

    @DeleteMapping("/horarios/{idHorario}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarHorario(@PathVariable Long idHorario, Authentication autenticacion) {
        horarioService.eliminar(idHorario, autenticacion.getName());
    }
}
