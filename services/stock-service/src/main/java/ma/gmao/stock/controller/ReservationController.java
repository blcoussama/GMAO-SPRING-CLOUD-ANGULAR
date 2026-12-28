package ma.gmao.stock.controller;

import java.util.List;

import jakarta.validation.Valid;
import ma.gmao.stock.dto.ReservationDto;
import ma.gmao.stock.dto.SortieRequete;
import ma.gmao.stock.dto.TransfertRequete;
import ma.gmao.stock.dto.TransfertResultatDto;
import ma.gmao.stock.entity.StatutReservation;
import ma.gmao.stock.service.ReservationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private static final String GESTION = "hasAnyRole('MAGASINIER', 'ADMIN')";

    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public Page<ReservationDto> lister(
            @RequestParam(required = false) Long otId,
            @RequestParam(required = false) Long pieceId,
            @RequestParam(required = false) List<StatutReservation> statut,
            @RequestParam(defaultValue = "false") boolean aPreparer,
            Pageable page) {
        return service.lister(otId, pieceId, statut, aPreparer, page);
    }

    @PostMapping("/{id}/transfert")
    @PreAuthorize(GESTION)
    public TransfertResultatDto transferer(@PathVariable Long id, @Valid @RequestBody TransfertRequete requete,
                                           @AuthenticationPrincipal Jwt jeton) {
        return service.transferer(id, requete, jeton.getSubject());
    }

    @PostMapping("/{id}/sorties")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GESTION)
    public ReservationDto sortir(@PathVariable Long id, @Valid @RequestBody SortieRequete requete,
                                 @AuthenticationPrincipal Jwt jeton) {
        return service.sortir(id, requete, jeton.getSubject());
    }
}
