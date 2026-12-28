package ma.gmao.maintenance.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ma.gmao.maintenance.entity.EtatEnvoi;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.entity.TypeOT;

/** Fiche complète d'un OT. */
public record OtDetailDto(
        Long id,
        String numero,
        TypeOT type,
        Long equipementId,
        Long panneId,
        int priorite,
        StatutOT statut,
        List<String> technicienIds,
        Instant dateCreation,
        Instant dateCloture,
        String description,
        PanneDto panne,
        List<Historique> historique,
        List<Affectation> affectations,
        List<Besoin> besoins,
        boolean piecesManquantes,
        CompteRenduDto compteRendu) {

    /** utilisateurId est null pour un changement fait par l'application. */
    public record Historique(StatutOT statut, Instant dateDebut, Instant dateFin, String utilisateurId,
                             String commentaire) {
    }

    public record Affectation(String technicienId, Instant dateAffectation) {
    }

    public record Besoin(Long id, Long pieceId, int quantite, UUID demandeId, EtatEnvoi etatEnvoi,
                         Instant dateDemande) {
    }
}
