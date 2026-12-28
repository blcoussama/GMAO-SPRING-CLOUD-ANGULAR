package ma.gmao.stock.controller;

import jakarta.validation.Valid;
import ma.gmao.stock.dto.ReservationDemandeRequete;
import ma.gmao.stock.dto.ReservationResultatDto;
import ma.gmao.stock.service.ReservationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Appels d'un service à l'autre : /internal/** n'est jamais routé par la Gateway. */
@RestController
@RequestMapping("/internal/reservations")
public class ReservationInterneController {

    private final ReservationService service;

    public ReservationInterneController(ReservationService service) {
        this.service = service;
    }

    /** Appelé par Maintenance, avec le jeton de l'utilisateur ou son compte de service pour une relance. */
    @PostMapping
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN', 'SERVICE')")
    public ReservationResultatDto reserver(@Valid @RequestBody ReservationDemandeRequete demande) {
        return service.reserver(demande);
    }
}
