package com.clinicavitalis.citas.controller;

import com.clinicavitalis.citas.dto.CancelarCitaRequestDTO;
import com.clinicavitalis.citas.dto.CitaDTO;
import com.clinicavitalis.citas.dto.CitaRequestDTO;
import com.clinicavitalis.citas.dto.ReprogramarCitaRequestDTO;
import com.clinicavitalis.citas.entity.Rol;
import com.clinicavitalis.citas.facade.ReservaFacade;
import com.clinicavitalis.citas.service.CitaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Agendamiento de citas (RF009–RF012) con avisos (RF014, RF015) y auditoría (RF018). */
@RestController
@RequestMapping("/api/citas")
public class CitaController {

    private final CitaService citaService;
    private final ReservaFacade reservaFacade;

    /** Las operaciones que cambian una cita pasan por la fachada (avisos y auditoría); las consultas, por el servicio. */
    public CitaController(CitaService citaService, ReservaFacade reservaFacade) {
        this.citaService = citaService;
        this.reservaFacade = reservaFacade;
    }

    /** Reserva: el paciente la deja PENDIENTE 5 minutos; recepción la registra CONFIRMADA. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('PACIENTE', 'RECEPCIONISTA')")
    public CitaDTO reservar(@Valid @RequestBody CitaRequestDTO solicitud, Authentication autenticacion) {
        return reservaFacade.reservar(solicitud, autenticacion.getName(), rolDe(autenticacion));
    }

    @PatchMapping("/{id}/confirmar")
    @PreAuthorize("hasRole('PACIENTE')")
    public CitaDTO confirmar(@PathVariable Long id, Authentication autenticacion) {
        return reservaFacade.confirmar(id, autenticacion.getName());
    }

    @PatchMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('PACIENTE', 'RECEPCIONISTA')")
    public CitaDTO cancelar(@PathVariable Long id, @Valid @RequestBody CancelarCitaRequestDTO solicitud,
                            Authentication autenticacion) {
        return reservaFacade.cancelar(id, solicitud.motivo(), autenticacion.getName(), rolDe(autenticacion));
    }

    /** RF011: el paciente reprograma su cita; recepción, la de cualquier paciente. */
    @PatchMapping("/{id}/reprogramar")
    @PreAuthorize("hasAnyRole('PACIENTE', 'RECEPCIONISTA')")
    public CitaDTO reprogramar(@PathVariable Long id, @Valid @RequestBody ReprogramarCitaRequestDTO solicitud,
                               Authentication autenticacion) {
        return reservaFacade.reprogramar(id, solicitud.fecha(), solicitud.hora(), autenticacion.getName(),
                rolDe(autenticacion));
    }

    @GetMapping("/mis-citas")
    @PreAuthorize("hasRole('PACIENTE')")
    public List<CitaDTO> misCitas(Authentication autenticacion) {
        return citaService.misCitas(autenticacion.getName());
    }

    /** El filtro JWT guarda el rol como autoridad "ROLE_<ROL>". */
    private static Rol rolDe(Authentication autenticacion) {
        return autenticacion.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(autoridad -> autoridad.startsWith("ROLE_"))
                .map(autoridad -> Rol.valueOf(autoridad.substring("ROLE_".length())))
                .findFirst()
                .orElseThrow();
    }
}
