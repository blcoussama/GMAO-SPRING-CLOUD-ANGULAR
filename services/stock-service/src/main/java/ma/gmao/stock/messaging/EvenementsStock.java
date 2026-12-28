package ma.gmao.stock.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.StatutReservation;
import ma.gmao.stock.entity.TypeMouvement;
import org.springframework.stereotype.Component;

/** Événements publiés par le Stock Service, au format des contrats. */
@Component
public class EvenementsStock {

    private static final String RESERVATIONS = "reservation-events";
    private static final String MOUVEMENTS = "stock-mouvements";
    private static final String ALERTES = "reappro-alertes";

    private final PublicationEvenements publication;

    public EvenementsStock(PublicationEvenements publication) {
        this.publication = publication;
    }

    /** Ce qui a changé les réservations d'un OT. */
    public enum Cause {
        DEMANDE, RECEPTION, TRANSFERT, CORRECTION_INVENTAIRE
    }

    public record LigneReservation(Long reservationId, Long pieceId, int quantiteDemandee, int quantiteReservee,
                                   int quantiteManquante, StatutReservation statut) {
    }

    public record ReservationPartielle(Long otId, UUID demandeId, Cause cause, List<LigneReservation> lignes) {
    }

    public record ReservationComplete(Long otId, UUID demandeId, Cause cause, List<LigneReservation> lignes) {
    }

    public record ReservationTransferee(Long pieceId, int quantite, Long reservationSourceId, Long otSourceId,
                                        Long reservationCibleId, Long otCibleId, String auteurId) {
    }

    public record MouvementEnregistre(Long mouvementId, Long pieceId, TypeMouvement typeMouvement, int quantite,
                                      int variation, int quantitePhysiqueApres, BigDecimal prixUnitaire, Long otId,
                                      Long commandeId, String motif, String utilisateurId, Instant date) {
    }

    public record AlerteReappro(Long pieceId, Long fournisseurId, BigDecimal prixUnitaire, int delaiApproJours,
                                int quantiteProposee, boolean urgente, Long otId, int quantiteDisponible,
                                int quantiteEnCommande, int quantiteManquante, int stockMin, int stockMax) {
    }

    /** complete décrit l'OT entier ; les lignes sont les réservations touchées par le changement. */
    public void reservation(Long otId, UUID demandeId, Cause cause, boolean complete, List<Reservation> touchees) {
        List<LigneReservation> lignes = touchees.stream()
                .map(ligne -> new LigneReservation(ligne.getId(), ligne.getPiece().getId(),
                        ligne.getQuantiteDemandee(), ligne.getQuantiteReservee(), ligne.getQuantiteManquante(),
                        ligne.getStatut()))
                .toList();
        publication.publier(RESERVATIONS, otId, complete
                ? new ReservationComplete(otId, demandeId, cause, lignes)
                : new ReservationPartielle(otId, demandeId, cause, lignes));
    }

    public void transfert(Reservation source, Reservation cible, int quantite, String auteurId) {
        publication.publier(RESERVATIONS, source.getOtId(), new ReservationTransferee(source.getPiece().getId(),
                quantite, source.getId(), source.getOtId(), cible.getId(), cible.getOtId(), auteurId));
    }

    public void mouvement(Mouvement mouvement) {
        Piece piece = mouvement.getPiece();
        publication.publier(MOUVEMENTS, piece.getId(), new MouvementEnregistre(mouvement.getId(), piece.getId(),
                mouvement.getType(), mouvement.getQuantite(), mouvement.getVariation(),
                mouvement.getQuantitePhysiqueApres(), piece.getPrixUnitaire(), mouvement.getOtId(),
                mouvement.getCommandeId(), mouvement.getMotif(), mouvement.getUtilisateurId(), mouvement.getDate()));
    }

    /** otBloque : OT à l'origine d'une alerte urgente, sinon null. */
    public void alerte(Piece piece, int quantiteProposee, int quantiteManquante, Long otBloque) {
        publication.publier(ALERTES, piece.getId(), new AlerteReappro(piece.getId(), piece.getFournisseurId(),
                piece.getPrixUnitaire(), piece.getDelaiAppro(), quantiteProposee, otBloque != null, otBloque,
                piece.getStock().getQuantiteDisponible(), piece.getStock().getQuantiteEnCommande(), quantiteManquante,
                piece.getStockMin(), piece.getStockMax()));
    }
}
