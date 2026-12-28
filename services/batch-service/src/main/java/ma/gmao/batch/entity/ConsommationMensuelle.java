package ma.gmao.batch.entity;

import java.math.BigDecimal;
import java.time.YearMonth;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Consommation réelle d'une pièce sur un mois : sorties pour OT moins retours. */
@Entity
public class ConsommationMensuelle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long pieceId;

    private YearMonth mois;

    /** Peut être négative si des pièces sorties un mois sont rendues le mois suivant. */
    private int quantite;

    private BigDecimal valeur = BigDecimal.ZERO;

    private int nbSorties;

    protected ConsommationMensuelle() {
        // Exigé par JPA
    }

    public ConsommationMensuelle(Long pieceId, YearMonth mois) {
        this.pieceId = pieceId;
        this.mois = mois;
    }

    public void sortir(int quantiteSortie, BigDecimal prixUnitaire) {
        ajouter(quantiteSortie, prixUnitaire);
        this.nbSorties++;
    }

    public void rendre(int quantiteRendue, BigDecimal prixUnitaire) {
        ajouter(-quantiteRendue, prixUnitaire);
    }

    private void ajouter(int variation, BigDecimal prixUnitaire) {
        this.quantite += variation;
        this.valeur = valeur.add(prixUnitaire.multiply(BigDecimal.valueOf(variation)));
    }

    public Long getPieceId() {
        return pieceId;
    }

    public YearMonth getMois() {
        return mois;
    }

    public int getQuantite() {
        return quantite;
    }

    public BigDecimal getValeur() {
        return valeur;
    }

    public int getNbSorties() {
        return nbSorties;
    }
}
