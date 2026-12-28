package ma.gmao.achat.messaging;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import ma.gmao.achat.config.RabbitConfig;
import ma.gmao.achat.messaging.CommandeFournisseur.Confirmation;
import ma.gmao.achat.messaging.CommandeFournisseur.Envoi;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Fournisseur simulé : confirme chaque commande après quelques secondes, avec une date de livraison. */
@Component
@ConditionalOnProperty("gmao.simulateur-fournisseur.actif")
public class SimulateurFournisseur {

    private static final ZoneId FUSEAU = ZoneId.of("Africa/Casablanca");

    private final RabbitTemplate rabbit;
    private final TraitementUnique traitement;
    private final Duration delai;

    public SimulateurFournisseur(RabbitTemplate rabbit, TraitementUnique traitement,
                                 @Value("${gmao.simulateur-fournisseur.delai}") Duration delai) {
        this.rabbit = rabbit;
        this.traitement = traitement;
        this.delai = delai;
    }

    @RabbitListener(queues = RabbitConfig.FILE_COMMANDES)
    public void recevoir(Envoi commande) throws InterruptedException {
        Thread.sleep(delai);
        traitement.traiterMessage(commande.messageId(), "CommandeRecueParLeFournisseur",
                () -> rabbit.convertAndSend(RabbitConfig.CONFIRMATIONS, RabbitConfig.CLE_CONFIRMATION,
                        repondre(commande)));
    }

    /** Livraison dans le plus long des délais d'approvisionnement des pièces commandées. */
    static Confirmation repondre(Envoi commande) {
        int delaiLivraison = commande.lignes().stream()
                .mapToInt(CommandeFournisseur.Ligne::delaiApproJours).max().orElse(0);
        return new Confirmation(UUID.randomUUID(), Instant.now(), commande.commandeId(), commande.numero(),
                LocalDate.now(FUSEAU).plusDays(delaiLivraison));
    }
}
