package ma.gmao.maintenance.messaging;

import java.time.Instant;
import java.util.List;

import ma.gmao.maintenance.entity.Affectation;
import ma.gmao.maintenance.entity.Gravite;
import ma.gmao.maintenance.entity.HistoriqueStatut;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.Panne;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.entity.TypeOT;
import org.springframework.stereotype.Component;

/** Événements du cycle de vie d'un OT, au format du contrat ot-events. */
@Component
public class EvenementsOt {

    private static final String TOPIC = "ot-events";

    private final PublicationEvenements publication;

    public EvenementsOt(PublicationEvenements publication) {
        this.publication = publication;
    }

    public record OtCree(Long otId, String numero, TypeOT type, Long equipementId, Long panneId, Gravite gravite,
                         boolean avecArret, Instant dateDeclaration, int priorite, StatutOT statut,
                         List<String> technicienIds, String auteurId, Instant dateCreation) {
    }

    public record OtStatutModifie(Long otId, Long equipementId, TypeOT type, boolean avecArret,
                                  StatutOT ancienStatut, StatutOT nouveauStatut, String auteurId,
                                  Instant dateChangement) {
    }

    public record OtPrioriteModifiee(Long otId, int anciennePriorite, int nouvellePriorite, String auteurId) {
    }

    public record OtAffectationModifiee(Long otId, List<String> technicienIds, String auteurId) {
    }

    public record OtCloture(Long otId, Long equipementId, String auteurId, Instant dateCloture) {
    }

    public record OtAnnule(Long otId, Long equipementId, boolean avecArret, StatutOT ancienStatut, String motif,
                           String auteurId, Instant dateAnnulation) {
    }

    /** Photo d'un OT avant une action, pour ne publier que ce qui change. */
    public record Etat(StatutOT statut, int priorite, List<String> technicienIds) {

        public static Etat de(OrdreTravail ot) {
            return new Etat(ot.getStatut(), ot.getPriorite(), techniciens(ot));
        }
    }

    /** Un OT préventif n'a ni panne, ni gravité, ni arrêt à mesurer. */
    public void creation(OrdreTravail ot) {
        Panne panne = ot.getPanne();
        publication.publier(TOPIC, ot.getId(), new OtCree(ot.getId(), ot.getNumero(), ot.getType(),
                ot.getEquipementId(), panne == null ? null : panne.getId(),
                panne == null ? null : panne.getGravite(), panne != null && panne.isAvecArret(),
                panne == null ? null : panne.getDateDeclaration(), ot.getPriorite(), ot.getStatut(),
                techniciens(ot), ot.getHistorique().getFirst().getUtilisateurId(), ot.getDateCreation()));
    }

    /** auteurId : utilisateur qui a fait l'action ; le statut garde son propre auteur, null pour l'application. */
    public void changements(OrdreTravail ot, Etat avant, String auteurId) {
        if (!avant.technicienIds().equals(techniciens(ot))) {
            publication.publier(TOPIC, ot.getId(),
                    new OtAffectationModifiee(ot.getId(), techniciens(ot), auteurId));
        }
        if (avant.statut() != ot.getStatut()) {
            publication.publier(TOPIC, ot.getId(), statut(ot, avant.statut()));
        }
        if (avant.priorite() != ot.getPriorite()) {
            publication.publier(TOPIC, ot.getId(),
                    new OtPrioriteModifiee(ot.getId(), avant.priorite(), ot.getPriorite(), auteurId));
        }
    }

    private static Object statut(OrdreTravail ot, StatutOT ancien) {
        HistoriqueStatut actuel = ot.getHistorique().getLast();
        boolean avecArret = ot.getPanne() != null && ot.getPanne().isAvecArret();
        return switch (ot.getStatut()) {
            case CLOTURE -> new OtCloture(ot.getId(), ot.getEquipementId(), actuel.getUtilisateurId(),
                    actuel.getDateDebut());
            case ANNULE -> new OtAnnule(ot.getId(), ot.getEquipementId(), avecArret, ancien,
                    actuel.getCommentaire(), actuel.getUtilisateurId(), actuel.getDateDebut());
            default -> new OtStatutModifie(ot.getId(), ot.getEquipementId(), ot.getType(), avecArret, ancien,
                    ot.getStatut(), actuel.getUtilisateurId(), actuel.getDateDebut());
        };
    }

    private static List<String> techniciens(OrdreTravail ot) {
        return ot.getAffectations().stream().map(Affectation::getTechnicienId).sorted().toList();
    }
}
