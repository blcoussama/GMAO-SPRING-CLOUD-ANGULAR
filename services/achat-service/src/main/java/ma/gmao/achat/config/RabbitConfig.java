package ma.gmao.achat.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/** Files durables, chacune avec sa file de rejet (nom.dlq) ; messages en JSON. */
@Configuration
public class RabbitConfig {

    public static final String COMMANDES = "commandes-fournisseurs";
    public static final String CLE_COMMANDE = "commande.envoyee";
    public static final String FILE_COMMANDES = "fournisseur.queue";

    public static final String CONFIRMATIONS = "commandes-confirmations";
    public static final String CLE_CONFIRMATION = "commande.confirmee";
    public static final String FILE_CONFIRMATIONS = "achat.confirmation.queue";

    @Bean
    Declarables filesDuFournisseur() {
        DirectExchange commandes = new DirectExchange(COMMANDES);
        DirectExchange confirmations = new DirectExchange(CONFIRMATIONS);
        Queue fileCommandes = file(FILE_COMMANDES);
        Queue fileConfirmations = file(FILE_CONFIRMATIONS);
        Binding envoi = BindingBuilder.bind(fileCommandes).to(commandes).with(CLE_COMMANDE);
        Binding reponse = BindingBuilder.bind(fileConfirmations).to(confirmations).with(CLE_CONFIRMATION);
        return new Declarables(commandes, confirmations, fileCommandes, fileConfirmations,
                rejet(FILE_COMMANDES), rejet(FILE_CONFIRMATIONS), envoi, reponse);
    }

    @Bean
    TopicExchange exchangeNotifications() {
        return new TopicExchange("notifications");
    }

    private static Queue file(String nom) {
        return QueueBuilder.durable(nom).deadLetterExchange("").deadLetterRoutingKey(nom + ".dlq").build();
    }

    private static Queue rejet(String nom) {
        return QueueBuilder.durable(nom + ".dlq").build();
    }

    @Bean
    MessageConverter messagesJson(JsonMapper json) {
        return new JacksonJsonMessageConverter(json);
    }
}
