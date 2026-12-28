package ma.gmao.equipement.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ma.gmao.equipement.dto.EquipementDto;
import ma.gmao.equipement.dto.EquipementRequete;
import ma.gmao.equipement.dto.HistoriquePannesDto;
import ma.gmao.equipement.entity.StatutEquipement;
import ma.gmao.equipement.service.EquipementService;
import ma.gmao.equipement.service.HistoriquePannesService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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

@RestController
@RequestMapping("/api/equipements")
public class EquipementController {

    private static final String GESTION = "hasAnyRole('RESP_MAINTENANCE', 'ADMIN')";

    private final EquipementService service;
    private final HistoriquePannesService pannes;

    public EquipementController(EquipementService service, HistoriquePannesService pannes) {
        this.service = service;
        this.pannes = pannes;
    }

    /** Aussi appelé par Analytics avec son compte de service (rôle SERVICE). */
    @GetMapping
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN', 'SERVICE')")
    public Page<EquipementDto> lister(
            @RequestParam(required = false) StatutEquipement statut,
            @RequestParam(required = false) Long atelierId,
            @RequestParam(required = false)
            @Min(value = 1, message = EquipementRequete.CRITICITE_INVALIDE)
            @Max(value = 3, message = EquipementRequete.CRITICITE_INVALIDE) Integer criticite,
            @RequestParam(required = false) String recherche,
            Pageable page) {
        return service.lister(statut, atelierId, criticite, recherche, page);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public EquipementDto lire(@PathVariable Long id) {
        return service.lire(id);
    }

    /** Lu dans Maintenance ; réponse 200 même s'il ne répond pas, avec disponible = false. */
    @GetMapping("/{id}/pannes")
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public HistoriquePannesDto listerPannes(@PathVariable Long id) {
        return pannes.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GESTION)
    public EquipementDto creer(@Valid @RequestBody EquipementRequete requete, @AuthenticationPrincipal Jwt jeton) {
        return service.creer(requete, jeton.getSubject());
    }

    @PutMapping("/{id}")
    @PreAuthorize(GESTION)
    public EquipementDto modifier(@PathVariable Long id, @Valid @RequestBody EquipementRequete requete,
                                  @AuthenticationPrincipal Jwt jeton) {
        return service.modifier(id, requete, jeton.getSubject());
    }

    @PatchMapping("/{id}/archivage")
    @PreAuthorize(GESTION)
    public EquipementDto archiver(@PathVariable Long id, @AuthenticationPrincipal Jwt jeton) {
        return service.archiver(id, jeton.getSubject());
    }
}
