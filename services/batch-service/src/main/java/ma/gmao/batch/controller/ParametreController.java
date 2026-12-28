package ma.gmao.batch.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import ma.gmao.batch.dto.ParametreDto;
import ma.gmao.batch.dto.ParametreRequete;
import ma.gmao.batch.service.ParametreService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ParametreController {

    private final ParametreService service;

    public ParametreController(ParametreService service) {
        this.service = service;
    }

    @GetMapping("/api/batch/parametres")
    @PreAuthorize("hasAnyRole('RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public List<ParametreDto> lister() {
        return service.lister();
    }

    @PutMapping("/api/batch/parametres")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ParametreDto> modifier(
            @RequestBody @NotEmpty(message = "Au moins un paramètre est attendu.") List<@Valid ParametreRequete> demandes) {
        return service.modifier(demandes);
    }

    /** Appel entre services, jamais routé par la Gateway : délai de rappel lu par Maintenance. */
    @GetMapping("/internal/parametres")
    @PreAuthorize("hasAnyRole('RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN', 'SERVICE')")
    public List<ParametreDto> listerPourUnService(@RequestParam(required = false) List<String> cle) {
        return cle == null || cle.isEmpty() ? service.lister() : service.lister(cle);
    }
}
