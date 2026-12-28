package ma.gmao.stock.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ma.gmao.stock.dto.DecisionDormanceDto;
import ma.gmao.stock.dto.DecisionDormanceRequete;
import ma.gmao.stock.dto.PieceCreationRequete;
import ma.gmao.stock.dto.PieceDto;
import ma.gmao.stock.dto.PieceModificationRequete;
import ma.gmao.stock.dto.SeuilsRequete;
import ma.gmao.stock.entity.ClasseAbc;
import ma.gmao.stock.entity.EtatDormance;
import ma.gmao.stock.service.DecisionDormanceService;
import ma.gmao.stock.service.PieceService;
import ma.gmao.stock.service.SeuilService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pieces")
public class PieceController {

    private static final String GESTION = "hasAnyRole('MAGASINIER', 'ADMIN')";
    private static final String CRITICITE_INVALIDE =
            "La criticité doit être 1 (critique), 2 (importante) ou 3 (secondaire).";

    private final PieceService pieces;
    private final DecisionDormanceService decisions;
    private final SeuilService seuils;

    public PieceController(PieceService pieces, DecisionDormanceService decisions, SeuilService seuils) {
        this.pieces = pieces;
        this.decisions = decisions;
        this.seuils = seuils;
    }

    /** Aussi appelé par Batch et Analytics avec leur compte de service. */
    @GetMapping
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN', 'SERVICE')")
    public Page<PieceDto> lister(
            @RequestParam(required = false) String recherche,
            @RequestParam(required = false) ClasseAbc classeAbc,
            @RequestParam(required = false)
            @Min(value = 1, message = CRITICITE_INVALIDE)
            @Max(value = 3, message = CRITICITE_INVALIDE) Integer criticite,
            @RequestParam(defaultValue = "false") boolean sousSeuilMin,
            @RequestParam(required = false) EtatDormance etatDormance,
            @RequestParam(required = false) List<Long> ids,
            Pageable page) {
        return pieces.lister(recherche, classeAbc, criticite, sousSeuilMin, etatDormance, ids, page);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public PieceDto lire(@PathVariable Long id) {
        return pieces.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GESTION)
    public PieceDto creer(@Valid @RequestBody PieceCreationRequete requete) {
        return pieces.creer(requete);
    }

    @PutMapping("/{id}")
    @PreAuthorize(GESTION)
    public PieceDto modifier(@PathVariable Long id, @Valid @RequestBody PieceModificationRequete requete) {
        return pieces.modifier(id, requete);
    }

    @PutMapping("/{id}/seuils")
    @PreAuthorize(GESTION)
    public PieceDto modifierSeuils(@PathVariable Long id, @Valid @RequestBody SeuilsRequete requete) {
        return seuils.modifier(id, requete);
    }

    @PostMapping("/{id}/decision-dormance")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GESTION)
    public DecisionDormanceDto decider(@PathVariable Long id, @Valid @RequestBody DecisionDormanceRequete requete,
                                       @AuthenticationPrincipal Jwt jeton) {
        return decisions.decider(id, requete, jeton.getSubject());
    }
}
