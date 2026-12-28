package ma.gmao.equipement.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Trace d'une action sur un équipement : qui l'a faite et quand. Jamais modifiée ni supprimée. */
@Entity
public class HistoriqueEquipement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Equipement equipement;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private ActionEquipement action;

    /** Identifiant Keycloak de l'utilisateur (claim sub du jeton). */
    private String utilisateurId;

    private Instant dateAction;

    /** Pièce ajoutée à la nomenclature ou retirée ; vide pour les autres actions. */
    private Long pieceId;

    private Integer quantiteMontee;

    protected HistoriqueEquipement() {
        // Exigé par JPA
    }

    public HistoriqueEquipement(Equipement equipement, ActionEquipement action, String utilisateurId,
                                Instant dateAction) {
        this.equipement = equipement;
        this.action = action;
        this.utilisateurId = utilisateurId;
        this.dateAction = dateAction;
    }

    /** Trace de l'ajout ou du retrait d'une pièce de la nomenclature. */
    public HistoriqueEquipement(LigneNomenclature ligne, ActionEquipement action, String utilisateurId,
                                Instant dateAction) {
        this(ligne.getEquipement(), action, utilisateurId, dateAction);
        this.pieceId = ligne.getPieceId();
        this.quantiteMontee = ligne.getQuantiteMontee();
    }

    public Long getId() {
        return id;
    }

    public Equipement getEquipement() {
        return equipement;
    }

    public ActionEquipement getAction() {
        return action;
    }

    public String getUtilisateurId() {
        return utilisateurId;
    }

    public Instant getDateAction() {
        return dateAction;
    }

    public Long getPieceId() {
        return pieceId;
    }

    public Integer getQuantiteMontee() {
        return quantiteMontee;
    }
}
