package ma.gmao.maintenance.controller;

import java.util.List;

import ma.gmao.maintenance.dto.PanneResumeDto;
import ma.gmao.maintenance.service.PanneService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Appels d'un service à l'autre : /internal/** n'est jamais routé par la Gateway. */
@RestController
@RequestMapping("/internal/pannes")
public class PanneInterneController {

    private final PanneService service;

    public PanneInterneController(PanneService service) {
        this.service = service;
    }

    /** Appelé par Equipement avec le jeton de l'utilisateur. */
    @GetMapping
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public List<PanneResumeDto> historique(@RequestParam Long equipementId) {
        return service.historique(equipementId);
    }
}
