package ma.gmao.maintenance.service;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import ma.gmao.maintenance.client.AnnuaireKeycloak;
import ma.gmao.maintenance.client.AppelsEquipement;
import ma.gmao.maintenance.client.EquipementClient.Equipement;
import ma.gmao.maintenance.dto.ChangementStatutRequete;
import ma.gmao.maintenance.dto.CompteRenduDto;
import ma.gmao.maintenance.dto.CompteRenduRequete;
import ma.gmao.maintenance.dto.OtDetailDto;
import ma.gmao.maintenance.dto.OtPreventifRequete;
import ma.gmao.maintenance.dto.OtResumeDto;
import ma.gmao.maintenance.dto.PlanificationRequete;
import ma.gmao.maintenance.dto.TechnicienDto;
import ma.gmao.maintenance.dto.ValidationRequete;
import ma.gmao.maintenance.entity.CompteRendu;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.entity.TypeOT;
import ma.gmao.maintenance.exception.MetierException;
import ma.gmao.maintenance.mapper.OtMapper;
import ma.gmao.maintenance.messaging.EvenementsOt;
import ma.gmao.maintenance.messaging.EvenementsOt.Etat;
import ma.gmao.maintenance.messaging.Notifications;
import ma.gmao.maintenance.messaging.Notifications.Destinataire;
import ma.gmao.maintenance.repository.FiltresOt;
import ma.gmao.maintenance.repository.OrdreTravailRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Vie d'un OT : planification, statuts, compte rendu, clôture et annulation. */
@Service
public class OtService {

    private final OrdreTravailRepository ots;
    private final AnnuaireKeycloak annuaire;
    private final AppelsEquipement equipements;
    private final EvenementsOt evenements;
    private final Notifications notifications;

    public OtService(OrdreTravailRepository ots, AnnuaireKeycloak annuaire, AppelsEquipement equipements,
                     EvenementsOt evenements, Notifications notifications) {
        this.ots = ots;
        this.annuaire = annuaire;
        this.equipements = equipements;
        this.evenements = evenements;
        this.notifications = notifications;
    }

    /** OT urgents d'abord, puis les plus anciens ; un technicien ne voit que les siens. */
    @Transactional(readOnly = true)
    public Page<OtResumeDto> lister(List<StatutOT> statuts, String technicienId, Long equipementId, TypeOT type,
                                    Utilisateur utilisateur, Pageable page) {
        String technicien = utilisateur.estLimiteASesOt() ? utilisateur.id() : technicienId;
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by("priorite", "dateCreation", "id"));
        return ots.findAll(FiltresOt.avec(statuts, technicien, equipementId, type), pageTriee)
                .map(OtMapper::versResume);
    }

    @Transactional(readOnly = true)
    public OtDetailDto lire(Long id, Utilisateur utilisateur) {
        return OtMapper.versDetail(trouver(id, utilisateur));
    }

    /** Intervention sans panne, planifiée à l'avance par le responsable. */
    @Transactional
    public OtDetailDto creerPreventif(OtPreventifRequete requete, Utilisateur utilisateur) {
        if (equipements.lire(requete.equipementId()).filter(Equipement::estArchive).isPresent()) {
            throw MetierException.equipementArchive();
        }
        exigerTechniciens(requete.technicienIds());
        OrdreTravail ot = ots.saveAndFlush(OrdreTravail.preventif(requete.equipementId(), requete.description(),
                requete.technicienIds(), requete.priorite(), utilisateur.id(), Instant.now()));
        evenements.creation(ot);
        notifications.prevenirTechniciens(List.copyOf(requete.technicienIds()), "OT_AFFECTE",
                ot.getNumero() + " vous est affecté.");
        return OtMapper.versDetail(ot);
    }

    @Transactional
    public OtDetailDto planifier(Long id, PlanificationRequete requete, Utilisateur utilisateur) {
        OrdreTravail ot = trouver(id, utilisateur);
        exigerTechniciens(requete.technicienIds());
        Etat avant = Etat.de(ot);
        ot.planifier(requete.technicienIds(), requete.priorite(), utilisateur.id(), Instant.now());
        List<String> nouveaux = requete.technicienIds().stream()
                .filter(technicien -> !avant.technicienIds().contains(technicien)).toList();
        notifications.prevenirTechniciens(nouveaux, "OT_AFFECTE", ot.getNumero() + " vous est affecté.");
        return enregistrer(ot, avant, utilisateur);
    }

    @Transactional
    public OtDetailDto avancer(Long id, ChangementStatutRequete requete, Utilisateur utilisateur) {
        OrdreTravail ot = trouver(id, utilisateur);
        Etat avant = Etat.de(ot);
        ot.avancer(requete.statut(), requete.commentaire(), utilisateur.id(), Instant.now());
        if (ot.getStatut() == StatutOT.TERMINE) {
            demanderValidation(ot);
        }
        return enregistrer(ot, avant, utilisateur);
    }

    @Transactional
    public CompteRenduDto saisirCompteRendu(Long id, CompteRenduRequete requete, Utilisateur utilisateur) {
        OrdreTravail ot = trouver(id, utilisateur);
        CompteRendu compteRendu = ot.saisirCompteRendu(requete.cause(), requete.actions(), utilisateur.id(),
                Instant.now());
        ots.saveAndFlush(ot);
        if (ot.getStatut() == StatutOT.TERMINE) {
            // Compte rendu corrigé après un renvoi : il attend de nouveau une validation
            demanderValidation(ot);
        }
        return OtMapper.versDto(compteRendu);
    }

    private void demanderValidation(OrdreTravail ot) {
        notifications.prevenir(Destinataire.MAINTENANCE, "OT_A_VALIDER",
                ot.getNumero() + " est terminé : son compte rendu attend votre validation.", false);
    }

    /** Valide le compte rendu et clôture l'OT, ou le renvoie au technicien avec un commentaire. */
    @Transactional
    public OtDetailDto decider(Long id, ValidationRequete requete, Utilisateur utilisateur) {
        OrdreTravail ot = trouver(id, utilisateur);
        Etat avant = Etat.de(ot);
        boolean sansCommentaire = requete.commentaire() == null || requete.commentaire().isBlank();
        switch (requete.decision()) {
            case VALIDER -> ot.cloturer(utilisateur.id(), requete.commentaire(), Instant.now());
            case RENVOYER -> {
                if (sansCommentaire) {
                    throw MetierException.commentaireObligatoire();
                }
                ot.renvoyerCompteRendu(requete.commentaire());
                notifications.prevenirTechniciens(avant.technicienIds(), "COMPTE_RENDU_RENVOYE",
                        ot.getNumero() + " : compte rendu à corriger. " + requete.commentaire());
            }
        }
        return enregistrer(ot, avant, utilisateur);
    }

    @Transactional
    public OtDetailDto annuler(Long id, String motif, Utilisateur utilisateur) {
        OrdreTravail ot = trouver(id, utilisateur);
        Etat avant = Etat.de(ot);
        ot.annuler(motif, utilisateur.id(), Instant.now());
        return enregistrer(ot, avant, utilisateur);
    }

    private OrdreTravail trouver(Long id, Utilisateur utilisateur) {
        OrdreTravail ot = ots.findById(id).orElseThrow(() -> MetierException.otIntrouvable(id));
        if (utilisateur.estLimiteASesOt() && !ot.estAffecteA(utilisateur.id())) {
            throw MetierException.otNonAffecte();
        }
        return ot;
    }

    private void exigerTechniciens(Set<String> technicienIds) {
        Set<String> connus = annuaire.techniciens().stream().map(TechnicienDto::id).collect(Collectors.toSet());
        technicienIds.stream().filter(id -> !connus.contains(id)).findFirst().ifPresent(id -> {
            throw MetierException.technicienIntrouvable(id);
        });
    }

    private OtDetailDto enregistrer(OrdreTravail ot, Etat avant, Utilisateur utilisateur) {
        OrdreTravail enregistre = ots.saveAndFlush(ot);
        evenements.changements(enregistre, avant, utilisateur.id());
        return OtMapper.versDetail(enregistre);
    }
}
