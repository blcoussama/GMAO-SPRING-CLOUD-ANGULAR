package ma.gmao.batch.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;

import ma.gmao.batch.calcul.Historique;
import ma.gmao.batch.entity.ConsommationMensuelle;
import ma.gmao.batch.repository.ConsommationMensuelleRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consommation réelle : seules les sorties pour un OT et les retours comptent. */
@Component
public class MouvementConsommateur {

    private final TraitementUnique traitement;
    private final ConsommationMensuelleRepository consommations;

    public MouvementConsommateur(TraitementUnique traitement, ConsommationMensuelleRepository consommations) {
        this.traitement = traitement;
        this.consommations = consommations;
    }

    record Mouvement(Long pieceId, String typeMouvement, int quantite, BigDecimal prixUnitaire, Instant date) {
    }

    @KafkaListener(topics = "stock-mouvements")
    public void recevoir(String message) {
        traitement.traiter(message, evenement -> {
            Mouvement mouvement = traitement.lire(evenement.payload(), Mouvement.class);
            switch (mouvement.typeMouvement()) {
                case "SORTIE_OT" -> duMois(mouvement).sortir(mouvement.quantite(), mouvement.prixUnitaire());
                case "RETOUR" -> duMois(mouvement).rendre(mouvement.quantite(), mouvement.prixUnitaire());
                default -> {
                    // Entrée, inventaire, retour fournisseur et rebut ne sont pas une consommation
                }
            }
        });
    }

    private ConsommationMensuelle duMois(Mouvement mouvement) {
        YearMonth mois = YearMonth.from(mouvement.date().atZone(Historique.FUSEAU));
        return consommations.findByPieceIdAndMois(mouvement.pieceId(), mois)
                .orElseGet(() -> consommations.save(new ConsommationMensuelle(mouvement.pieceId(), mois)));
    }
}
