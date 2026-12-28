package ma.gmao.notification.controller;

import ma.gmao.notification.dto.CompteurDto;
import ma.gmao.notification.dto.NotificationDto;
import ma.gmao.notification.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Chacun ne voit que ses propres notifications. */
@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN')")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping("/moi")
    public Page<NotificationDto> lister(@RequestParam(required = false) Boolean lu, Authentication authentification,
                                        Pageable page) {
        return service.lister(authentification.getName(), lu, page);
    }

    @GetMapping("/moi/compteur")
    public CompteurDto compter(Authentication authentification) {
        return service.compter(authentification.getName());
    }

    @PatchMapping("/{id}/lu")
    public NotificationDto marquerLue(@PathVariable Long id, Authentication authentification) {
        return service.marquerLue(id, authentification.getName());
    }
}
