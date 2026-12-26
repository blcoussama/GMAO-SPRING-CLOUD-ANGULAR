package ma.gmao.stock.dto;

import java.time.Instant;

import ma.gmao.stock.entity.TypeDecision;

/** Décision enregistrée ; mouvementId est vide si la décision n'a pas changé le stock. */
public record DecisionDormanceDto(
        Long id,
        Long pieceId,
        TypeDecision decision,
        String motif,
        String auteurId,
        Instant date,
        Long mouvementId) {
}
