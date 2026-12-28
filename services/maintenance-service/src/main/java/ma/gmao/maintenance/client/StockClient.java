package ma.gmao.maintenance.client;

import java.util.List;
import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient("stock-service")
public interface StockClient {

    @PostMapping("/internal/reservations")
    Resultat reserver(@RequestBody Demande demande);

    /** Le même demandeId peut être renvoyé : le Stock Service ne réserve qu'une fois. */
    record Demande(UUID demandeId, Long otId, int priorite, List<LigneDemande> lignes) {
    }

    record LigneDemande(Long pieceId, int quantite) {
    }

    /** complete : plus aucune pièce ne manque à l'OT, toutes demandes confondues. */
    record Resultat(UUID demandeId, boolean complete, List<LigneResultat> lignes) {
    }

    record LigneResultat(Long reservationId, Long pieceId, int quantiteDemandee, int quantiteReservee,
                         int quantiteManquante) {
    }
}
