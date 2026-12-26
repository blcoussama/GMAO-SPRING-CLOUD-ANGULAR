package ma.gmao.stock.dto;

import java.time.Instant;

import ma.gmao.stock.entity.TypeMouvement;

/** Mouvement enregistré ; variation est l'effet signé sur le stock physique. */
public record MouvementDto(
        Long id,
        Long pieceId,
        TypeMouvement type,
        int quantite,
        int variation,
        int quantitePhysiqueApres,
        Long otId,
        Long commandeId,
        String motif,
        String utilisateurId,
        Instant date) {
}
