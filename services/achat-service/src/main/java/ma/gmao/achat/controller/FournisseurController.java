package ma.gmao.achat.controller;

import jakarta.validation.Valid;
import ma.gmao.achat.dto.FournisseurDto;
import ma.gmao.achat.dto.FournisseurRequete;
import ma.gmao.achat.service.FournisseurService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/fournisseurs")
@PreAuthorize("hasAnyRole('MAGASINIER', 'ADMIN')")
public class FournisseurController {

    private static final String LECTURE = "hasAnyRole('MAGASINIER', 'ADMIN', 'RESP_MAINTENANCE')";

    private final FournisseurService service;

    public FournisseurController(FournisseurService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(LECTURE)
    public Page<FournisseurDto> lister(@RequestParam(defaultValue = "") String recherche, Pageable page) {
        return service.lister(recherche, page);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURE)
    public FournisseurDto lire(@PathVariable Long id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FournisseurDto creer(@Valid @RequestBody FournisseurRequete requete) {
        return service.creer(requete);
    }

    @PutMapping("/{id}")
    public FournisseurDto modifier(@PathVariable Long id, @Valid @RequestBody FournisseurRequete requete) {
        return service.modifier(id, requete);
    }
}
