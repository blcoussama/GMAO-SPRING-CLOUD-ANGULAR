package ma.gmao.stock.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Pièce réservée pour un ordre de travail. Chaque méthode met aussi à jour la quantité réservée du stock :
 * celle-ci est toujours la somme des quantités réservées et pas encore sorties.
 */
@Entity
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Piece piece;

    /** Ordre de travail (Maintenance Service). */
    private Long otId;

    private UUID demandeId;

    /** Priorité de l'OT : 1 = urgente, 2 = normale, 3 = basse. */
    private int priorite;

    private int quantiteDemandee;

    /** Total réservé, y compris ce qui est déjà sorti. */
    private int quantiteReservee;

    private int quantiteSortie;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutReservation statut;

    private Instant dateDemande;

    /** Verrou optimiste : une sortie et un transfert simultanés ne peuvent pas prendre la même pièce. */
    @Version
    private long version;

    protected Reservation() {
        // Exigé par JPA
    }

    /** Réserve ce qui est disponible, dans la limite de la demande ; le reste est manquant. */
    public Reservation(Piece piece, Long otId, UUID demandeId, int priorite, int quantiteDemandee,
                       Instant dateDemande) {
        this.piece = piece;
        this.otId = otId;
        this.demandeId = demandeId;
        this.priorite = priorite;
        this.quantiteDemandee = quantiteDemandee;
        this.dateDemande = dateDemande;
        reserver(Math.min(quantiteDemandee, piece.getStock().getQuantiteDisponible()));
    }

    /** Réserve une quantité de plus, au plus la quantité manquante et le stock disponible. */
    public final void reserver(int quantite) {
        piece.getStock().reserver(quantite);
        this.quantiteReservee += quantite;
        actualiserStatut();
    }

    /** Rend au stock disponible une quantité réservée et pas encore sortie : elle redevient manquante. */
    public void reduire(int quantite) {
        piece.getStock().reserver(-quantite);
        this.quantiteReservee -= quantite;
        actualiserStatut();
    }

    /**
     * Enregistre des pièces remises au technicien ; le stock physique est diminué par le mouvement.
     * Au-delà du réservé, l'excédent couvre d'abord la quantité manquante.
     */
    public void sortir(int quantite) {
        piece.getStock().reserver(-Math.min(quantite, getQuantiteASortir()));
        this.quantiteSortie += quantite;
        this.quantiteReservee = Math.max(quantiteReservee, Math.min(quantiteDemandee, quantiteSortie));
        actualiserStatut();
    }

    /** OT clôturé ou annulé : ce qui n'est pas sorti redevient disponible. */
    public void liberer() {
        int nonSortie = getQuantiteASortir();
        piece.getStock().reserver(-nonSortie);
        this.quantiteReservee -= nonSortie;
        this.statut = StatutReservation.LIBEREE;
    }

    public void changerPriorite(int priorite) {
        this.priorite = priorite;
    }

    private void actualiserStatut() {
        if (getQuantiteManquante() > 0) {
            this.statut = StatutReservation.PARTIELLE;
        } else {
            this.statut = getQuantiteASortir() > 0 ? StatutReservation.COMPLETE : StatutReservation.SORTIE;
        }
    }

    /** Réservée et pas encore remise au technicien. */
    public int getQuantiteASortir() {
        return Math.max(0, quantiteReservee - quantiteSortie);
    }

    public int getQuantiteManquante() {
        return quantiteDemandee - quantiteReservee;
    }

    /** Ni entièrement sortie, ni libérée. */
    public boolean estActive() {
        return statut == StatutReservation.PARTIELLE || statut == StatutReservation.COMPLETE;
    }

    public Long getId() {
        return id;
    }

    public Piece getPiece() {
        return piece;
    }

    public Long getOtId() {
        return otId;
    }

    public UUID getDemandeId() {
        return demandeId;
    }

    public int getPriorite() {
        return priorite;
    }

    public int getQuantiteDemandee() {
        return quantiteDemandee;
    }

    public int getQuantiteReservee() {
        return quantiteReservee;
    }

    public int getQuantiteSortie() {
        return quantiteSortie;
    }

    public StatutReservation getStatut() {
        return statut;
    }

    public Instant getDateDemande() {
        return dateDemande;
    }
}
