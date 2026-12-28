package ma.gmao.equipement.messaging;

import ma.gmao.equipement.service.EtatEquipementService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Vie des OT, publiée par Maintenance : elle change l'état de l'équipement. */
@Component
public class OtConsommateur {

    private final TraitementUnique traitement;
    private final EtatEquipementService etats;

    public OtConsommateur(TraitementUnique traitement, EtatEquipementService etats) {
        this.traitement = traitement;
        this.etats = etats;
    }

    /** avecArret et nouveauStatut sont absents de certains événements. */
    record Ot(Long otId, Long equipementId, Boolean avecArret, String nouveauStatut) {
    }

    @KafkaListener(topics = "ot-events")
    public void recevoir(String message) {
        traitement.traiter(message, evenement -> {
            switch (evenement.type()) {
                case "OtCree" -> {
                    Ot ot = traitement.lire(evenement.payload(), Ot.class);
                    etats.ouvrirOt(ot.otId(), ot.equipementId(), ot.avecArret());
                }
                case "OtStatutModifie" -> {
                    Ot ot = traitement.lire(evenement.payload(), Ot.class);
                    if ("TERMINE".equals(ot.nouveauStatut())) {
                        etats.terminerOt(ot.otId());
                    }
                }
                case "OtCloture", "OtAnnule" ->
                        etats.fermerOt(traitement.lire(evenement.payload(), Ot.class).otId());
                default -> {
                    // Priorité et affectation : sans effet sur l'état de l'équipement
                }
            }
        });
    }
}
