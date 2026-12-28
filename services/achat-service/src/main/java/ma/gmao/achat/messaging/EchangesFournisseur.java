package ma.gmao.achat.messaging;

import java.time.Instant;
import java.util.UUID;

import ma.gmao.achat.config.RabbitConfig;
import ma.gmao.achat.entity.Commande;
import ma.gmao.achat.messaging.CommandeFournisseur.Confirmation;
import ma.gmao.achat.messaging.CommandeFournisseur.Envoi;
import ma.gmao.achat.service.CommandeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Envoi des commandes au fournisseur, une fois enregistrées, et réception de ses confirmations. */
@Component
public class EchangesFournisseur {

    private static final Logger log = LoggerFactory.getLogger(EchangesFournisseur.class);

    private final ApplicationEventPublisher application;
    private final RabbitTemplate rabbit;
    private final TraitementUnique traitement;
    private final CommandeService commandes;

    public EchangesFournisseur(ApplicationEventPublisher application, RabbitTemplate rabbit,
                               TraitementUnique traitement, @Lazy CommandeService commandes) {
        this.application = application;
        this.rabbit = rabbit;
        this.traitement = traitement;
        this.commandes = commandes;
    }

    /** À appeler dans la transaction qui crée la commande. */
    public void envoyer(Commande commande) {
        application.publishEvent(new Envoi(UUID.randomUUID(), Instant.now(), commande.getId(), commande.getNumero(),
                commande.getFournisseurId(), commande.getDateCommande(), commande.getLignes().stream()
                .map(ligne -> new CommandeFournisseur.Ligne(ligne.getPieceId(), ligne.getQuantite(),
                        ligne.getPrixUnitaire(), ligne.getDelaiApproJours()))
                .toList()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void transmettre(Envoi envoi) {
        try {
            rabbit.convertAndSend(RabbitConfig.COMMANDES, RabbitConfig.CLE_COMMANDE, envoi);
        } catch (RuntimeException e) {
            // La commande est enregistrée : sans confirmation, le magasinier peut l'annuler et la refaire
            log.error("Commande {} non transmise au fournisseur : {}", envoi.numero(), e.toString());
        }
    }

    @RabbitListener(queues = RabbitConfig.FILE_CONFIRMATIONS)
    public void confirmer(Confirmation confirmation) {
        traitement.traiterMessage(confirmation.messageId(), "CommandeConfirmee",
                () -> commandes.confirmer(confirmation.commandeId(), confirmation.dateLivraisonPrevue()));
    }
}
