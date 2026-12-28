package ma.gmao.stock.controller;

import jakarta.validation.Valid;
import ma.gmao.stock.dto.ParametresCalculRequete;
import ma.gmao.stock.dto.ParametresCalculResultatDto;
import ma.gmao.stock.service.SeuilService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Appels d'un service à l'autre : /internal/** n'est jamais routé par la Gateway. */
@RestController
@RequestMapping("/internal/pieces")
public class PieceInterneController {

    private final SeuilService service;

    public PieceInterneController(SeuilService service) {
        this.service = service;
    }

    /** Appelé par Batch à la fin du calcul mensuel, avec son compte de service gmao-batch (rôle ADMIN). */
    @PutMapping("/parametres")
    @PreAuthorize("hasRole('ADMIN')")
    public ParametresCalculResultatDto enregistrerCalcul(@Valid @RequestBody ParametresCalculRequete requete) {
        return service.enregistrerCalcul(requete);
    }
}
