package ma.gmao.analytics.entity;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Temps passé par un OT dans chaque étape, mis à jour à chaque changement de statut. */
@Entity
public class FaitTempsArret {

    @Id
    private Long otId;

    private Long equipementId;

    private boolean correctif;

    private boolean avecArret;

    /** Signalement de la panne. */
    private Instant debut;

    /** Passage à TERMINE. */
    private Instant fin;

    private boolean annule;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Etape etape;

    private Instant debutEtape;

    @Column(name = "prise_en_charge_s")
    private long priseEnCharge;

    @Column(name = "diagnostic_s")
    private long diagnostic;

    @Column(name = "attente_piece_s")
    private long attentePiece;

    @Column(name = "reparation_s")
    private long reparation;

    @ElementCollection
    @CollectionTable(name = "technicien_ot", joinColumns = @JoinColumn(name = "ot_id"))
    @Column(name = "technicien_id")
    @BatchSize(size = 100)
    private Set<String> technicienIds = new HashSet<>();

    protected FaitTempsArret() {
        // Exigé par JPA
    }

    public FaitTempsArret(Long otId, Long equipementId, boolean correctif, boolean avecArret, Instant debut) {
        this.otId = otId;
        this.equipementId = equipementId;
        this.correctif = correctif;
        this.avecArret = avecArret;
        this.debut = debut;
        this.etape = Etape.PRISE_EN_CHARGE;
        this.debutEtape = debut;
    }

    /** Ferme l'étape en cours ; plusieurs passages par la même étape s'additionnent. */
    public void changerStatut(String statut, Instant date) {
        fermerEtape(date);
        this.etape = Etape.de(statut);
        this.debutEtape = etape == null ? null : date;
        if (etape == null) {
            this.fin = date;
        }
    }

    private void fermerEtape(Instant date) {
        if (etape == null) {
            return;
        }
        long duree = Math.max(0, Duration.between(debutEtape, date).toSeconds());
        switch (etape) {
            case PRISE_EN_CHARGE -> priseEnCharge += duree;
            case DIAGNOSTIC -> diagnostic += duree;
            case ATTENTE_PIECE -> attentePiece += duree;
            case REPARATION -> reparation += duree;
        }
    }

    public void annuler() {
        this.annule = true;
        this.etape = null;
        this.debutEtape = null;
    }

    public void affecter(Collection<String> techniciens) {
        technicienIds.retainAll(techniciens);
        technicienIds.addAll(techniciens);
    }

    /** Durée d'une étape en minutes ; l'étape en cours est comptée jusqu'à maintenant. */
    public long minutes(Etape demandee, Instant maintenant) {
        long secondes = switch (demandee) {
            case PRISE_EN_CHARGE -> priseEnCharge;
            case DIAGNOSTIC -> diagnostic;
            case ATTENTE_PIECE -> attentePiece;
            case REPARATION -> reparation;
        };
        if (demandee == etape) {
            secondes += Math.max(0, Duration.between(debutEtape, maintenant).toSeconds());
        }
        return secondes / 60;
    }

    public Long getOtId() {
        return otId;
    }

    public Long getEquipementId() {
        return equipementId;
    }

    public Instant getDebut() {
        return debut;
    }

    public boolean isTermine() {
        return fin != null;
    }

    public boolean isAnnule() {
        return annule;
    }

    public Set<String> getTechnicienIds() {
        return Set.copyOf(technicienIds);
    }
}
