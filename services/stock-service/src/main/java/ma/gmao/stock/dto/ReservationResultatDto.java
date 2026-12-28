package ma.gmao.stock.dto;

import java.util.List;
import java.util.UUID;

import ma.gmao.stock.entity.StatutReservation;

/** Résultat d'une demande ; complete : plus aucune pièce ne manque à l'OT, toutes demandes confondues. */
public record ReservationResultatDto(UUID demandeId, Long otId, boolean complete, List<Ligne> lignes) {

    public record Ligne(Long reservationId, Long pieceId, int quantiteDemandee, int quantiteReservee,
                        int quantiteManquante, StatutReservation statut) {
    }
}
