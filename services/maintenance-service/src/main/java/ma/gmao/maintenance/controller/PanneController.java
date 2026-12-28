package ma.gmao.maintenance.controller;

import jakarta.validation.Valid;
import ma.gmao.maintenance.dto.PanneRequete;
import ma.gmao.maintenance.dto.SignalementDto;
import ma.gmao.maintenance.service.PanneService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pannes")
public class PanneController {

    private final PanneService service;

    public PanneController(PanneService service) {
        this.service = service;
    }

    /** confirmer : créer un second OT alors que l'équipement en a déjà un en cours. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'ADMIN')")
    public SignalementDto signaler(@Valid @RequestBody PanneRequete requete,
                                   @RequestParam(defaultValue = "false") boolean confirmer,
                                   Authentication authentification) {
        return service.signaler(requete, confirmer, authentification.getName());
    }
}
