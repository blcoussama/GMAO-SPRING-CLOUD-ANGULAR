package ma.gmao.maintenance.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ma.gmao.maintenance.client.AppelsEquipement;
import ma.gmao.maintenance.client.EquipementClient.Equipement;
import ma.gmao.maintenance.dto.PanneRequete;
import ma.gmao.maintenance.dto.PanneResumeDto;
import ma.gmao.maintenance.dto.SignalementDto;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.Panne;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.exception.MetierException;
import ma.gmao.maintenance.mapper.OtMapper;
import ma.gmao.maintenance.messaging.EvenementsOt;
import ma.gmao.maintenance.messaging.Notifications;
import ma.gmao.maintenance.messaging.Notifications.Destinataire;
import ma.gmao.maintenance.repository.OrdreTravailRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Signalement des pannes : chacune crée automatiquement un OT. */
@Service
public class PanneService {

    private final OrdreTravailRepository ots;
    private final AppelsEquipement equipements;
    private final TransactionTemplate transaction;
    private final EvenementsOt evenements;
    private final Notifications notifications;

    public PanneService(OrdreTravailRepository ots, AppelsEquipement equipements, TransactionTemplate transaction,
                        EvenementsOt evenements, Notifications notifications) {
        this.ots = ots;
        this.equipements = equipements;
        this.transaction = transaction;
        this.evenements = evenements;
        this.notifications = notifications;
    }

    /**
     * L'équipement est lu avant d'ouvrir la transaction : une réponse lente ne bloque pas la base. S'il ne peut pas
     * être lu, la panne est quand même enregistrée, avec la priorité normale.
     */
    public SignalementDto signaler(PanneRequete requete, boolean confirmer, String utilisateurId) {
        Optional<Equipement> equipement = equipements.lire(requete.equipementId());
        if (equipement.filter(Equipement::estArchive).isPresent()) {
            throw MetierException.equipementArchive();
        }
        int priorite = equipement.map(lu -> Priorites.calculer(lu.criticite(), requete.gravite()))
                .orElse(Priorites.PAR_DEFAUT);
        return transaction.execute(etat -> {
            SignalementDto signalement = creer(requete, confirmer, priorite, utilisateurId);
            prevenirResponsable(signalement, equipement);
            return signalement;
        });
    }

    private SignalementDto creer(PanneRequete requete, boolean confirmer, int priorite, String utilisateurId) {
        if (!confirmer) {
            ots.findFirstByEquipementIdAndStatutNotInOrderByIdDesc(requete.equipementId(), StatutOT.finis())
                    .ifPresent(ot -> {
                        throw MetierException.otDejaEnCours(ot);
                    });
        }
        Panne panne = new Panne(requete.equipementId(), requete.description(), requete.gravite(),
                requete.avecArret(), Instant.now(), utilisateurId);
        OrdreTravail ot = ots.save(new OrdreTravail(panne, priorite));
        evenements.creation(ot);
        return new SignalementDto(OtMapper.versDto(panne), OtMapper.versResume(ot));
    }

    /** Aussi par e-mail si l'équipement est critique. */
    private void prevenirResponsable(SignalementDto signalement, Optional<Equipement> equipement) {
        String libelle = equipement.map(lu -> lu.code() + " (criticité " + lu.criticite() + ")")
                .orElse("n° " + signalement.panne().equipementId());
        notifications.prevenir(Destinataire.MAINTENANCE, "PANNE_SIGNALEE", "Panne signalée sur l'équipement "
                        + libelle + " : " + signalement.ot().numero() + " créé.",
                equipement.filter(lu -> lu.criticite() == 1).isPresent());
    }

    /** De la plus récente à la plus ancienne. */
    @Transactional(readOnly = true)
    public List<PanneResumeDto> historique(Long equipementId) {
        return ots.findByEquipementIdAndPanneIsNotNullOrderByPanneDateDeclarationDescIdDesc(equipementId).stream()
                .map(OtMapper::versPanneResume)
                .toList();
    }
}
