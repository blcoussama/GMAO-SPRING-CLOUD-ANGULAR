package ma.gmao.achat.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import ma.gmao.achat.entity.StatutCommande;

public record CommandeDto(
        Long id,
        String numero,
        Long fournisseurId,
        StatutCommande statut,
        Instant dateCommande,
        LocalDate dateLivraisonPrevue,
        boolean enRetard,
        String motifAnnulation,
        List<Ligne> lignes,
        List<Reception> receptions) {

    public record Ligne(Long pieceId, int quantite, int quantiteRecue, BigDecimal prixUnitaire,
                        Long demandeAchatId) {
    }

    public record Reception(Long id, Instant dateReception, String auteurId, List<LigneRecue> lignes) {
    }

    public record LigneRecue(Long pieceId, int quantiteRecue) {
    }
}
