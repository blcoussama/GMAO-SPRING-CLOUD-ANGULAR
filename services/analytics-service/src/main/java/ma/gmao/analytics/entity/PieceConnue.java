package ma.gmao.analytics.entity;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Copie de la classe, de l'état et de la valeur du stock d'une pièce (Stock Service). */
@Entity
public class PieceConnue {

    @Id
    private Long id;

    private String classeAbc;

    private int criticite;

    private String etatDormance;

    private BigDecimal valeurStock;

    protected PieceConnue() {
        // Exigé par JPA
    }

    public PieceConnue(Long id, String classeAbc, int criticite, String etatDormance, BigDecimal valeurStock) {
        this.id = id;
        this.classeAbc = classeAbc;
        this.criticite = criticite;
        this.etatDormance = etatDormance;
        this.valeurStock = valeurStock;
    }

    public String getClasseAbc() {
        return classeAbc;
    }

    public int getCriticite() {
        return criticite;
    }

    public boolean estDormante() {
        return "DORMANTE".equals(etatDormance);
    }

    public BigDecimal getValeurStock() {
        return valeurStock;
    }
}
