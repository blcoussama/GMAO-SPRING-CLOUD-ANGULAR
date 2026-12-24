package ma.gmao.equipement.controller;

import java.util.List;

import ma.gmao.equipement.dto.AtelierDto;
import ma.gmao.equipement.service.AtelierService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ateliers")
public class AtelierController {

    private final AtelierService service;

    public AtelierController(AtelierService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
    public List<AtelierDto> lister() {
        return service.lister();
    }
}
