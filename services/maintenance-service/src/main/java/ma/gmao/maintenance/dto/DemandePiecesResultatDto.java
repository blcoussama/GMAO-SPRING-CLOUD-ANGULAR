package ma.gmao.maintenance.dto;

import java.util.List;
import java.util.UUID;

import ma.gmao.maintenance.entity.StatutOT;

/** Résultat d'une demande de pièces ; les quantités réservées sont null tant qu'elle attend d'être envoyée. */
public record DemandePiecesResultatDto(UUID demandeId, Etat etat, StatutOT otStatut, List<Ligne> lignes) {

    public enum Etat {
        COMPLETE, PARTIELLE, EN_ATTENTE_ENVOI
    }

    public record Ligne(Long pieceId, int quantiteDemandee, Long reservationId, Integer quantiteReservee,
                        Integer quantiteManquante) {
    }
}
