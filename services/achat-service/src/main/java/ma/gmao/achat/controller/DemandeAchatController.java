package ma.gmao.achat.controller;

import java.util.List;

import jakarta.validation.Valid;
import ma.gmao.achat.dto.DecisionDemandeAchatRequete;
import ma.gmao.achat.dto.DemandeAchatDto;
import ma.gmao.achat.dto.DemandeAchatRequete;
import ma.gmao.achat.entity.StatutDA;
import ma.gmao.achat.service.DemandeAchatService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/demandes-achat")
@PreAuthorize("hasAnyRole('MAGASINIER', 'ADMIN')")
public class DemandeAchatController {

    private static final String LECTURE = "hasAnyRole('MAGASINIER', 'ADMIN', 'RESP_MAINTENANCE')";

    private final DemandeAchatService service;

    public DemandeAchatController(DemandeAchatService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(LECTURE)
    public Page<DemandeAchatDto> lister(
            @RequestParam(required = false) List<StatutDA> statut,
            @RequestParam(required = false) Boolean urgente,
            @RequestParam(required = false) Long pieceId,
            @RequestParam(required = false) Long fournisseurId,
            Pageable page) {
        return service.lister(statut, urgente, pieceId, fournisseurId, page);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURE)
    public DemandeAchatDto lire(@PathVariable Long id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DemandeAchatDto creer(@Valid @RequestBody DemandeAchatRequete requete, Authentication authentification) {
        return service.creer(requete, authentification.getName());
    }

    @PatchMapping("/{id}")
    public DemandeAchatDto decider(@PathVariable Long id, @Valid @RequestBody DecisionDemandeAchatRequete requete,
                                   Authentication authentification) {
        return service.decider(id, requete, authentification.getName());
    }
}
