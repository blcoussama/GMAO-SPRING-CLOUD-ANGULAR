package ma.gmao.maintenance.controller;

import java.util.List;

import jakarta.validation.Valid;
import ma.gmao.maintenance.dto.AnnulationRequete;
import ma.gmao.maintenance.dto.ChangementStatutRequete;
import ma.gmao.maintenance.dto.CompteRenduDto;
import ma.gmao.maintenance.dto.CompteRenduRequete;
import ma.gmao.maintenance.dto.DemandePiecesRequete;
import ma.gmao.maintenance.dto.DemandePiecesResultatDto;
import ma.gmao.maintenance.dto.OtDetailDto;
import ma.gmao.maintenance.dto.OtPreventifRequete;
import ma.gmao.maintenance.dto.OtResumeDto;
import ma.gmao.maintenance.dto.PiecesProposeesDto;
import ma.gmao.maintenance.dto.PlanificationRequete;
import ma.gmao.maintenance.dto.ValidationRequete;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.entity.TypeOT;
import ma.gmao.maintenance.service.DemandePiecesService;
import ma.gmao.maintenance.service.OtService;
import ma.gmao.maintenance.service.Utilisateur;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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

/** Un technicien n'accède qu'aux OT qui lui sont affectés : contrôle fait dans les services. */
@RestController
@RequestMapping("/api/ot")
public class OtController {

    private static final String TOUS = "hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')";
    private static final String RESPONSABLE = "hasAnyRole('RESP_MAINTENANCE', 'ADMIN')";

    private final OtService ots;
    private final DemandePiecesService demandes;

    public OtController(OtService ots, DemandePiecesService demandes) {
        this.ots = ots;
        this.demandes = demandes;
    }

    @GetMapping
    @PreAuthorize(TOUS)
    public Page<OtResumeDto> lister(
            @RequestParam(required = false) List<StatutOT> statut,
            @RequestParam(required = false) String technicienId,
            @RequestParam(required = false) Long equipementId,
            @RequestParam(required = false) TypeOT type,
            Authentication authentification,
            Pageable page) {
        return ots.lister(statut, technicienId, equipementId, type, Utilisateur.de(authentification), page);
    }

    @PostMapping
    @PreAuthorize(RESPONSABLE)
    @ResponseStatus(HttpStatus.CREATED)
    public OtDetailDto creerPreventif(@Valid @RequestBody OtPreventifRequete requete,
                                      Authentication authentification) {
        return ots.creerPreventif(requete, Utilisateur.de(authentification));
    }

    @GetMapping("/{id}")
    @PreAuthorize(TOUS)
    public OtDetailDto lire(@PathVariable Long id, Authentication authentification) {
        return ots.lire(id, Utilisateur.de(authentification));
    }

    @PutMapping("/{id}/planification")
    @PreAuthorize(RESPONSABLE)
    public OtDetailDto planifier(@PathVariable Long id, @Valid @RequestBody PlanificationRequete requete,
                                 Authentication authentification) {
        return ots.planifier(id, requete, Utilisateur.de(authentification));
    }

    @PatchMapping("/{id}/statut")
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'ADMIN')")
    public OtDetailDto avancer(@PathVariable Long id, @Valid @RequestBody ChangementStatutRequete requete,
                               Authentication authentification) {
        return ots.avancer(id, requete, Utilisateur.de(authentification));
    }

    @GetMapping("/{id}/pieces-proposees")
    @PreAuthorize(TOUS)
    public PiecesProposeesDto proposerPieces(@PathVariable Long id, Authentication authentification) {
        return demandes.proposer(id, Utilisateur.de(authentification));
    }

    /** 202 quand le Stock Service ne répond pas : la demande sera renvoyée automatiquement. */
    @PostMapping("/{id}/besoins-pieces")
    @PreAuthorize(TOUS)
    public ResponseEntity<DemandePiecesResultatDto> demanderPieces(
            @PathVariable Long id, @Valid @RequestBody DemandePiecesRequete requete, Authentication authentification) {
        DemandePiecesResultatDto resultat = demandes.demander(id, requete, Utilisateur.de(authentification));
        boolean enAttente = resultat.etat() == DemandePiecesResultatDto.Etat.EN_ATTENTE_ENVOI;
        return ResponseEntity.status(enAttente ? HttpStatus.ACCEPTED : HttpStatus.OK).body(resultat);
    }

    @PutMapping("/{id}/compte-rendu")
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'ADMIN')")
    public CompteRenduDto saisirCompteRendu(@PathVariable Long id, @Valid @RequestBody CompteRenduRequete requete,
                                            Authentication authentification) {
        return ots.saisirCompteRendu(id, requete, Utilisateur.de(authentification));
    }

    @PostMapping("/{id}/validation")
    @PreAuthorize(RESPONSABLE)
    public OtDetailDto decider(@PathVariable Long id, @Valid @RequestBody ValidationRequete requete,
                               Authentication authentification) {
        return ots.decider(id, requete, Utilisateur.de(authentification));
    }

    @PostMapping("/{id}/annulation")
    @PreAuthorize(RESPONSABLE)
    public OtDetailDto annuler(@PathVariable Long id, @Valid @RequestBody AnnulationRequete requete,
                               Authentication authentification) {
        return ots.annuler(id, requete.motif(), Utilisateur.de(authentification));
    }
}
