package ma.gmao.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Version;

/** Emplacement et quantités d'une pièce au magasin. */
@Entity
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private Piece piece;

    private String emplacement;

    private int quantitePhysique;

    /** Réservée pour des OT et pas encore sortie. */
    private int quantiteReservee;

    /** Demandes d'achat ouvertes et commandes non reçues. */
    private int quantiteEnCommande;

    /** Demande d'achat rejetée : pas de nouvelle alerte avant le prochain mouvement. */
    private boolean alertesSuspendues;

    /** Verrou optimiste : de deux modifications simultanées, la seconde échoue et doit relire le stock. */
    @Version
    private long version;

    protected Stock() {
        // Exigé par JPA
    }

    Stock(Piece piece, String emplacement) {
        this.piece = piece;
        this.emplacement = emplacement;
    }

    /** Applique un mouvement ; les limites de chaque type sont contrôlées avant par le service. */
    public void appliquer(int variation) {
        int nouvelleQuantite = quantitePhysique + variation;
        if (nouvelleQuantite < 0) {
            throw new IllegalStateException("Le stock physique ne peut pas devenir négatif.");
        }
        this.quantitePhysique = nouvelleQuantite;
        this.alertesSuspendues = false;
    }

    /** Jamais négative, même si une réception dépasse la quantité attendue. */
    public void changerEnCommande(int variation) {
        this.quantiteEnCommande = Math.max(0, quantiteEnCommande + variation);
    }

    public void suspendreAlertes() {
        this.alertesSuspendues = true;
    }

    public boolean isAlertesSuspendues() {
        return alertesSuspendues;
    }

    /** Réserve une quantité, ou la rend disponible si elle est négative ; seule Reservation l'appelle. */
    void reserver(int quantite) {
        int nouvelleQuantite = quantiteReservee + quantite;
        if (nouvelleQuantite < 0 || quantite > getQuantiteDisponible()) {
            throw new IllegalStateException("La quantité réservée doit rester entre 0 et le stock physique.");
        }
        this.quantiteReservee = nouvelleQuantite;
    }

    /** Stock physique moins les quantités réservées. */
    public int getQuantiteDisponible() {
        return quantitePhysique - quantiteReservee;
    }

    public Long getId() {
        return id;
    }

    public String getEmplacement() {
        return emplacement;
    }

    public int getQuantitePhysique() {
        return quantitePhysique;
    }

    public int getQuantiteReservee() {
        return quantiteReservee;
    }

    public int getQuantiteEnCommande() {
        return quantiteEnCommande;
    }
}
