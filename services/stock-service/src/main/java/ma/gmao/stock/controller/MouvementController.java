package ma.gmao.stock.controller;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import ma.gmao.stock.dto.MouvementDto;
import ma.gmao.stock.dto.MouvementRequete;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.service.MouvementService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mouvements")
public class MouvementController {

    private final MouvementService service;

    public MouvementController(MouvementService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public Page<MouvementDto> lister(
            @RequestParam(required = false) Long pieceId,
            @RequestParam(required = false) Long otId,
            @RequestParam(required = false) List<TypeMouvement> type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
            Pageable page) {
        return service.lister(pieceId, otId, type, debut, fin, page);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MAGASINIER', 'ADMIN')")
    public MouvementDto enregistrer(@Valid @RequestBody MouvementRequete requete,
                                    @AuthenticationPrincipal Jwt jeton) {
        return service.enregistrer(requete, jeton.getSubject());
    }
}
