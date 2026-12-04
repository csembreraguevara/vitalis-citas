package com.clinicavitalis.citas.controller;

import com.clinicavitalis.citas.dto.DashboardDTOs.DashboardAdmin;
import com.clinicavitalis.citas.dto.DashboardDTOs.ResumenDia;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Indicadores de la página de inicio según el rol. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** Indicadores de gestión (OE1 a OE5): solo el administrador. */
    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public DashboardAdmin administrador() {
        return dashboardService.administrador();
    }

    /** Resumen del día: recepción ve todas las citas, el médico solo las suyas. */
    @GetMapping("/dia")
    @PreAuthorize("hasAnyRole('RECEPCIONISTA', 'MEDICO')")
    public ResumenDia resumenDelDia(Authentication autenticacion) {
        Rol rol = autenticacion.getAuthorities().stream()
                .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""))
                .map(Rol::valueOf).findFirst().orElseThrow();
        return dashboardService.resumenDelDia(autenticacion.getName(), rol);
    }
}
