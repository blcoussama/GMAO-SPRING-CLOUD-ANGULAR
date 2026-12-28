package ma.gmao.stock.dto;

import java.time.Instant;
import java.util.UUID;

import ma.gmao.stock.entity.StatutReservation;

/** Réservation d'une pièce pour un OT ; quantiteReservee comprend ce qui est déjà sorti. */
public record ReservationDto(
        Long id,
        Long otId,
        Long pieceId,
        String pieceReference,
        String pieceDesignation,
        UUID demandeId,
        int priorite,
        int quantiteDemandee,
        int quantiteReservee,
        int quantiteManquante,
        int quantiteSortie,
        Instant dateDemande,
        StatutReservation statut) {
}
