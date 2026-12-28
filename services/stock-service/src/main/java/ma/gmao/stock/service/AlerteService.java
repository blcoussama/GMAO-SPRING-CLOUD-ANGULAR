package ma.gmao.stock.service;

import java.util.List;

import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.messaging.EvenementsStock;
import ma.gmao.stock.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Alertes de réapprovisionnement, vérifiées après chaque changement qui peut faire baisser le stock utile. */
@Service
public class AlerteService {

    private final ReservationRepository reservations;
    private final EvenementsStock evenements;

    public AlerteService(ReservationRepository reservations, EvenementsStock evenements) {
        this.reservations = reservations;
        this.evenements = evenements;
    }

    /** Alerte ordinaire, sans OT bloqué. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean verifier(Piece piece) {
        return verifier(piece, null);
    }

    /**
     * Alerte si disponible + en commande − manquant ≤ seuil min, sauf si la quantité proposée est nulle ou si la
     * dernière demande d'achat a été rejetée sans nouveau mouvement depuis. Un OT bloqué rend l'alerte urgente.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean verifier(Piece piece, Long otBloque) {
        if (piece.getStock().isAlertesSuspendues()) {
            return false;
        }
        int manquante = quantiteManquante(piece);
        int enCommande = piece.getStock().getQuantiteEnCommande();
        int attendu = piece.getStock().getQuantiteDisponible() + enCommande;
        if (attendu - manquante > piece.getStockMin()) {
            return false;
        }
        int proposee = Math.max(piece.getStockMax() - attendu, manquante - enCommande);
        if (proposee <= 0) {
            return false;
        }
        evenements.alerte(piece, proposee, manquante, otBloque);
        return true;
    }

    private int quantiteManquante(Piece piece) {
        return reservations.manques(List.of(piece.getId())).stream()
                .mapToInt(manque -> Math.toIntExact(manque.quantite())).sum();
    }
}
