package ma.gmao.equipement.service;

import ma.gmao.equipement.entity.OtOuvert;
import ma.gmao.equipement.repository.EquipementRepository;
import ma.gmao.equipement.repository.OtOuvertRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** État de l'équipement déduit de ses OT : en panne tant qu'un OT avec arrêt n'est ni terminé ni annulé. */
@Service
public class EtatEquipementService {

    private static final Logger log = LoggerFactory.getLogger(EtatEquipementService.class);

    private final EquipementRepository equipements;
    private final OtOuvertRepository ots;

    public EtatEquipementService(EquipementRepository equipements, OtOuvertRepository ots) {
        this.equipements = equipements;
        this.ots = ots;
    }

    @Transactional
    public void ouvrirOt(Long otId, Long equipementId, boolean avecArret) {
        if (!equipements.existsById(equipementId)) {
            // Panne signalée pendant que ce service était arrêté : l'identifiant n'avait pas pu être vérifié
            log.warn("OT {} ignoré : l'équipement {} n'existe pas", otId, equipementId);
            return;
        }
        ots.save(new OtOuvert(otId, equipementId, avecArret));
        actualiser(equipementId);
    }

    @Transactional
    public void terminerOt(Long otId) {
        ots.findById(otId).ifPresent(ot -> {
            ot.terminer();
            actualiser(ot.getEquipementId());
        });
    }

    /** OT clôturé ou annulé. */
    @Transactional
    public void fermerOt(Long otId) {
        ots.findById(otId).ifPresent(ot -> {
            ots.delete(ot);
            actualiser(ot.getEquipementId());
        });
    }

    private void actualiser(Long equipementId) {
        ots.flush();
        boolean enPanne = ots.existsByEquipementIdAndAvecArretTrueAndTermineFalse(equipementId);
        equipements.findById(equipementId).orElseThrow().signalerPanne(enPanne);
    }
}
