package ma.gmao.maintenance.controller;

import java.util.List;

import ma.gmao.maintenance.client.AnnuaireKeycloak;
import ma.gmao.maintenance.dto.TechnicienDto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/techniciens")
public class TechnicienController {

    private final AnnuaireKeycloak annuaire;

    public TechnicienController(AnnuaireKeycloak annuaire) {
        this.annuaire = annuaire;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('RESP_MAINTENANCE', 'ADMIN')")
    public List<TechnicienDto> lister() {
        return annuaire.techniciens();
    }
}
