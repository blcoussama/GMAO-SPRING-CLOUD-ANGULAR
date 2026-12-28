package ma.gmao.achat.controller;

import java.util.List;

import jakarta.validation.Valid;
import ma.gmao.achat.dto.AnnulationCommandeRequete;
import ma.gmao.achat.dto.CommandeDto;
import ma.gmao.achat.dto.CommandeRequete;
import ma.gmao.achat.dto.ReceptionRequete;
import ma.gmao.achat.entity.StatutCommande;
import ma.gmao.achat.service.CommandeService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/commandes")
@PreAuthorize("hasAnyRole('MAGASINIER', 'ADMIN')")
public class CommandeController {

    private static final String LECTURE = "hasAnyRole('MAGASINIER', 'ADMIN', 'RESP_MAINTENANCE')";

    private final CommandeService service;

    public CommandeController(CommandeService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(LECTURE)
    public Page<CommandeDto> lister(
            @RequestParam(required = false) List<StatutCommande> statut,
            @RequestParam(required = false) Long fournisseurId,
            @RequestParam(required = false) Boolean enRetard,
            Pageable page) {
        return service.lister(statut, fournisseurId, enRetard, page);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURE)
    public CommandeDto lire(@PathVariable Long id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommandeDto passer(@Valid @RequestBody CommandeRequete requete, Authentication authentification) {
        return service.passer(requete.demandeAchatIds(), authentification.getName());
    }

    @PostMapping("/{id}/receptions")
    @ResponseStatus(HttpStatus.CREATED)
    public CommandeDto recevoir(@PathVariable Long id, @Valid @RequestBody ReceptionRequete requete,
                                Authentication authentification) {
        return service.recevoir(id, requete, authentification.getName());
    }

    /** Le motif est facultatif. */
    @PostMapping("/{id}/annulation")
    public CommandeDto annuler(@PathVariable Long id,
                               @Valid @RequestBody(required = false) AnnulationCommandeRequete requete,
                               Authentication authentification) {
        return service.annuler(id, requete == null ? null : requete.motif(), authentification.getName());
    }
}
