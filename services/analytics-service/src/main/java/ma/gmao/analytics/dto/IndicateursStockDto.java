package ma.gmao.analytics.dto;

import java.math.BigDecimal;
import java.util.List;

/** Montants en DH, taux entre 0 et 1 ; donneesAJour est faux quand le Stock Service n'a pas répondu. */
public record IndicateursStockDto(BigDecimal valeurStock, BigDecimal valeurImmobilisee, int nbDemandes,
                                  int nbRuptures, Double tauxServiceReel, List<Classe> repartitionAbc,
                                  List<Cellule> matrice, List<Mois> parMois, boolean donneesAJour) {

    public record Classe(String classeAbc, int nbPieces, BigDecimal valeurStock) {
    }

    public record Cellule(int criticite, String classeAbc, int nbPieces, BigDecimal valeurStock) {
    }

    public record Mois(String mois, BigDecimal valeurStock, int nbDemandes, int nbRuptures, Double tauxServiceReel,
                       int quantiteConsommee) {
    }
}
