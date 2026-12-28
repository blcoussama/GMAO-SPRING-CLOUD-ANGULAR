package ma.gmao.analytics.entity;

import java.time.YearMonth;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Alertes, commandes et réceptions d'une pièce sur un mois. */
@Entity
public class FaitAchat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long pieceId;

    private YearMonth mois;

    private int nbAlertes;

    private int quantiteCommandee;

    private int quantiteRecue;

    protected FaitAchat() {
        // Exigé par JPA
    }

    public FaitAchat(Long pieceId, YearMonth mois) {
        this.pieceId = pieceId;
        this.mois = mois;
    }

    public void ajouterAlerte() {
        this.nbAlertes++;
    }

    public void ajouterCommande(int quantite) {
        this.quantiteCommandee += quantite;
    }

    public void ajouterReception(int quantite) {
        this.quantiteRecue += quantite;
    }

    public int getNbAlertes() {
        return nbAlertes;
    }

    public int getQuantiteCommandee() {
        return quantiteCommandee;
    }

    public int getQuantiteRecue() {
        return quantiteRecue;
    }
}
