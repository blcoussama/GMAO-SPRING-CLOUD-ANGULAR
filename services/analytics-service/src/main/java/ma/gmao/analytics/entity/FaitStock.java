package ma.gmao.analytics.entity;

import java.math.BigDecimal;
import java.time.YearMonth;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Demandes, ruptures, consommation et valeur du stock d'une pièce sur un mois. */
@Entity
public class FaitStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long pieceId;

    private YearMonth mois;

    private int nbDemandes;

    private int nbRuptures;

    /** Sorties pour OT moins retours. */
    private int quantiteConsommee;

    /** Null sans mouvement dans le mois : la valeur du mois précédent reste la bonne. */
    private BigDecimal valeurStock;

    protected FaitStock() {
        // Exigé par JPA
    }

    public FaitStock(Long pieceId, YearMonth mois) {
        this.pieceId = pieceId;
        this.mois = mois;
    }

    public void ajouterDemande(boolean rupture) {
        this.nbDemandes++;
        if (rupture) {
            this.nbRuptures++;
        }
    }

    public void ajouterMouvement(int consommation, BigDecimal valeurApres) {
        this.quantiteConsommee += consommation;
        this.valeurStock = valeurApres;
    }

    public Long getPieceId() {
        return pieceId;
    }

    public YearMonth getMois() {
        return mois;
    }

    public int getNbDemandes() {
        return nbDemandes;
    }

    public int getNbRuptures() {
        return nbRuptures;
    }

    public int getQuantiteConsommee() {
        return quantiteConsommee;
    }

    public BigDecimal getValeurStock() {
        return valeurStock;
    }
}
