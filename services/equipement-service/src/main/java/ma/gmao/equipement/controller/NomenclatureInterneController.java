package ma.gmao.equipement.controller;

import java.util.List;

import ma.gmao.equipement.dto.CriticitePieceDto;
import ma.gmao.equipement.service.NomenclatureService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Appels d'un service à l'autre : /internal/** n'est jamais routé par la Gateway. */
@RestController
@RequestMapping("/internal/nomenclatures")
public class NomenclatureInterneController {

    private final NomenclatureService service;

    public NomenclatureInterneController(NomenclatureService service) {
        this.service = service;
    }

    /** Appelé par Batch avec son compte de service gmao-batch (rôle ADMIN). */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<CriticitePieceDto> criticitesPieces() {
        return service.criticitesPieces();
    }
}
