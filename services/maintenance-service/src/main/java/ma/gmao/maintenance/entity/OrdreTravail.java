package ma.gmao.maintenance.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import ma.gmao.maintenance.exception.MetierException;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Ordre de travail (OT) : son statut ne change que par les méthodes de cette classe, qui appliquent les règles. */
@Entity
public class OrdreTravail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private TypeOT type;

    /** Vide pour un OT préventif. */
    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
    private Panne panne;

    /** Travail à faire d'un OT préventif ; un OT correctif est décrit par sa panne. */
    private String description;

    /** Équipement (Equipement Service). */
    private Long equipementId;

    /** 1 = urgente, 2 = normale, 3 = basse. */
    private int priorite;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutOT statut;

    /** Une réservation de l'OT est partielle dans le Stock Service. */
    private boolean reservationPartielle;

    private Instant dateCreation;

    private Instant dateCloture;

    @OneToMany(mappedBy = "ordreTravail", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<HistoriqueStatut> historique = new ArrayList<>();

    @OneToMany(mappedBy = "ordreTravail", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<Affectation> affectations = new ArrayList<>();

    @OneToMany(mappedBy = "ordreTravail", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<BesoinPiece> besoins = new ArrayList<>();

    @OneToMany(mappedBy = "ordreTravail", cascade = CascadeType.ALL)
    private List<CompteRendu> comptesRendus = new ArrayList<>();

    /** Verrou optimiste : deux changements simultanés ne peuvent pas partir du même statut. */
    @Version
    private long version;

    protected OrdreTravail() {
        // Exigé par JPA
    }

    /** OT correctif, créé avec le signalement de la panne. */
    public OrdreTravail(Panne panne, int priorite) {
        this.type = TypeOT.CORRECTIF;
        this.panne = panne;
        this.equipementId = panne.getEquipementId();
        this.priorite = priorite;
        this.dateCreation = panne.getDateDeclaration();
        changerStatut(StatutOT.CREE, panne.getDeclarantId(), null, dateCreation);
    }

    /** OT préventif : sans panne, planifié dès sa création. */
    public static OrdreTravail preventif(Long equipementId, String description, Collection<String> technicienIds,
                                         int priorite, String auteurId, Instant date) {
        OrdreTravail ot = new OrdreTravail();
        ot.type = TypeOT.PREVENTIF;
        ot.equipementId = equipementId;
        ot.description = description;
        ot.priorite = priorite;
        ot.dateCreation = date;
        technicienIds.forEach(technicien -> ot.affectations.add(new Affectation(ot, technicien, date)));
        ot.changerStatut(StatutOT.PLANIFIE, auteurId, null, date);
        return ot;
    }

    /** Remplace les techniciens affectés ; un OT créé devient planifié. */
    public void planifier(Collection<String> technicienIds, Integer nouvellePriorite, String utilisateurId,
                          Instant date) {
        exigerEnCours();
        affectations.removeIf(affectation -> !technicienIds.contains(affectation.getTechnicienId()));
        technicienIds.stream().filter(technicien -> !estAffecteA(technicien))
                .forEach(technicien -> affectations.add(new Affectation(this, technicien, date)));
        if (nouvellePriorite != null) {
            this.priorite = nouvellePriorite;
        }
        if (statut == StatutOT.CREE) {
            changerStatut(StatutOT.PLANIFIE, utilisateurId, null, date);
        }
    }

    /** Passages demandés par le technicien ou le responsable ; les autres ont leur propre méthode. */
    public void avancer(StatutOT cible, String commentaire, String utilisateurId, Instant date) {
        boolean permis = switch (cible) {
            case EN_DIAGNOSTIC -> statut == StatutOT.PLANIFIE;
            case EN_REPARATION -> statut == StatutOT.EN_DIAGNOSTIC || statut == StatutOT.EN_ATTENTE_PIECE;
            case TERMINE -> statut == StatutOT.EN_REPARATION;
            default -> false;
        };
        if (!permis) {
            throw MetierException.transitionInterdite(statut, cible);
        }
        if (cible == StatutOT.EN_REPARATION && isPiecesManquantes()) {
            throw MetierException.piecesManquantes();
        }
        if (cible == StatutOT.TERMINE && getCompteRendu() == null) {
            throw MetierException.compteRenduAbsent();
        }
        changerStatut(cible, utilisateurId, commentaire, date);
    }

    /**
     * Enregistre une demande de pièces, en attente d'envoi au Stock Service. Un OT préventif prépare les siennes dès
     * sa planification.
     */
    public void demanderPieces(UUID demandeId, Map<Long, Integer> quantites, Instant date) {
        if (!peutDemanderDesPieces()) {
            throw MetierException.statutIncompatible(statut);
        }
        quantites.forEach((pieceId, quantite) ->
                besoins.add(new BesoinPiece(this, pieceId, quantite, demandeId, date)));
    }

    /** Le Stock Service a traité la demande ; complete : plus aucune pièce ne manque à l'OT. */
    public void enregistrerReservation(UUID demandeId, boolean complete, Instant date) {
        besoins.stream().filter(besoin -> besoin.getDemandeId().equals(demandeId))
                .forEach(BesoinPiece::marquerEnvoye);
        actualiserReservations(complete, date);
    }

    private boolean peutDemanderDesPieces() {
        return statut == StatutOT.EN_DIAGNOSTIC || statut == StatutOT.EN_REPARATION
                || (type == TypeOT.PREVENTIF && statut == StatutOT.PLANIFIE);
    }

    /**
     * Une pièce manque : l'OT passe en attente, sans intervention d'un utilisateur. Toutes réservées : la réparation
     * est autorisée, mais c'est le technicien qui la commence.
     */
    public void actualiserReservations(boolean complete, Instant date) {
        this.reservationPartielle = !complete;
        if (!complete && peutDemanderDesPieces()) {
            changerStatut(StatutOT.EN_ATTENTE_PIECE, null, null, date);
        }
    }

    /** Demande refusée par le Stock Service : une pièce n'existe pas. */
    public void retirerDemande(UUID demandeId) {
        besoins.removeIf(besoin -> besoin.getDemandeId().equals(demandeId));
    }

    /** Pendant la réparation, ou après un renvoi par le responsable. */
    public CompteRendu saisirCompteRendu(String cause, String actions, String auteurId, Instant date) {
        CompteRendu compteRendu = getCompteRendu();
        if (compteRendu != null && compteRendu.getStatut() == StatutCompteRendu.VALIDE) {
            throw MetierException.compteRenduValide();
        }
        boolean renvoye = statut == StatutOT.TERMINE && compteRendu != null
                && compteRendu.getStatut() == StatutCompteRendu.RENVOYE;
        if (statut != StatutOT.EN_REPARATION && !renvoye) {
            throw MetierException.statutIncompatible(statut);
        }
        if (compteRendu == null) {
            compteRendu = new CompteRendu(this);
            comptesRendus.add(compteRendu);
        }
        compteRendu.saisir(cause, actions, auteurId, date);
        return compteRendu;
    }

    /** Valide le compte rendu et clôture l'OT. */
    public void cloturer(String utilisateurId, String commentaire, Instant date) {
        exigerCompteRenduAValider().valider();
        this.dateCloture = date;
        changerStatut(StatutOT.CLOTURE, utilisateurId, commentaire, date);
    }

    /** L'OT reste terminé : le technicien doit corriger son compte rendu. */
    public void renvoyerCompteRendu(String commentaire) {
        exigerCompteRenduAValider().renvoyer(commentaire);
    }

    public void annuler(String motif, String utilisateurId, Instant date) {
        exigerEnCours();
        changerStatut(StatutOT.ANNULE, utilisateurId, motif, date);
    }

    private CompteRendu exigerCompteRenduAValider() {
        CompteRendu compteRendu = getCompteRendu();
        if (statut != StatutOT.TERMINE || compteRendu.getStatut() != StatutCompteRendu.A_VALIDER) {
            throw MetierException.statutIncompatible(statut);
        }
        return compteRendu;
    }

    private void exigerEnCours() {
        if (!statut.estEnCours()) {
            throw MetierException.statutIncompatible(statut);
        }
    }

    /** Ferme la période du statut précédent et ouvre celle du nouveau. */
    private void changerStatut(StatutOT nouveau, String utilisateurId, String commentaire, Instant date) {
        if (!historique.isEmpty()) {
            historique.getLast().terminer(date);
        }
        historique.add(new HistoriqueStatut(this, nouveau, date, utilisateurId, commentaire));
        this.statut = nouveau;
    }

    public boolean estAffecteA(String technicienId) {
        return affectations.stream().anyMatch(affectation -> affectation.getTechnicienId().equals(technicienId));
    }

    /** Réservation partielle ou demande pas encore reçue par le Stock Service : la réparation ne peut pas commencer. */
    public boolean isPiecesManquantes() {
        return reservationPartielle
                || besoins.stream().anyMatch(besoin -> besoin.getEtatEnvoi() == EtatEnvoi.EN_ATTENTE_ENVOI);
    }

    /** Numéro affiché, par exemple OT-0153. */
    public String getNumero() {
        return "OT-%04d".formatted(id);
    }

    public Long getId() {
        return id;
    }

    public TypeOT getType() {
        return type;
    }

    public Panne getPanne() {
        return panne;
    }

    public String getDescription() {
        return panne == null ? description : panne.getDescription();
    }

    public Long getEquipementId() {
        return equipementId;
    }

    public int getPriorite() {
        return priorite;
    }

    public StatutOT getStatut() {
        return statut;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public Instant getDateCloture() {
        return dateCloture;
    }

    public List<HistoriqueStatut> getHistorique() {
        return List.copyOf(historique);
    }

    public List<Affectation> getAffectations() {
        return List.copyOf(affectations);
    }

    public List<BesoinPiece> getBesoins() {
        return List.copyOf(besoins);
    }

    /** Null tant que le technicien n'a rien saisi ; un OT a au plus un compte rendu. */
    public CompteRendu getCompteRendu() {
        return comptesRendus.isEmpty() ? null : comptesRendus.getFirst();
    }
}
