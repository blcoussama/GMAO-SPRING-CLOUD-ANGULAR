package ma.gmao.batch.controller;

import ma.gmao.batch.dto.ExecutionDto;
import ma.gmao.batch.entity.Declenchement;
import ma.gmao.batch.service.CalculMensuelService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/batch")
@PreAuthorize("hasRole('ADMIN')")
public class CalculMensuelController {

    private final CalculMensuelService service;

    public CalculMensuelController(CalculMensuelService service) {
        this.service = service;
    }

    /** Réponse immédiate ; l'avancement se lit dans la liste des exécutions. */
    @PostMapping("/calcul-mensuel/lancer")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ExecutionDto lancer(Authentication authentification) {
        return service.lancer(Declenchement.MANUEL, authentification.getName());
    }

    @GetMapping("/executions")
    public Page<ExecutionDto> lister(Pageable page) {
        return service.lister(page);
    }
}
