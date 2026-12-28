package ma.gmao.equipement.controller;

import java.util.List;

import jakarta.validation.Valid;
import ma.gmao.equipement.dto.LigneNomenclatureDto;
import ma.gmao.equipement.dto.LigneNomenclatureRequete;
import ma.gmao.equipement.service.NomenclatureService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/equipements/{id}/nomenclature")
public class NomenclatureController {

    private static final String GESTION = "hasAnyRole('RESP_MAINTENANCE', 'ADMIN')";

    private final NomenclatureService service;

    public NomenclatureController(NomenclatureService service) {
        this.service = service;
    }

    /** Aussi appelé par Maintenance pour proposer les pièces d'un OT. */
    @GetMapping
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public List<LigneNomenclatureDto> lister(@PathVariable Long id) {
        return service.lister(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GESTION)
    public LigneNomenclatureDto ajouter(@PathVariable Long id, @Valid @RequestBody LigneNomenclatureRequete requete,
                                        @AuthenticationPrincipal Jwt jeton) {
        return service.ajouter(id, requete, jeton.getSubject());
    }

    @DeleteMapping("/{ligneId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(GESTION)
    public void retirer(@PathVariable Long id, @PathVariable Long ligneId, @AuthenticationPrincipal Jwt jeton) {
        service.retirer(id, ligneId, jeton.getSubject());
    }
}
