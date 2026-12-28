package ma.gmao.stock.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.repository.PieceRepository;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.jdbc.JdbcTestUtils;

/** Aller-retour avec un vrai broker : lecture, publication après validation et rejet après 3 essais. */
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.listener.auto-startup=true",
        "spring.kafka.consumer.group-id=stock-service",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.kafka.producer.properties.max.block.ms=10000"})
@EmbeddedKafka(partitions = 1, topics = {"ot-events", "achat-events", "achat-events.DLT", "stock-mouvements"})
class EchangesKafkaTest {

    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private PieceRepository pieces;
    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void nettoyer() {
        JdbcTestUtils.deleteFromTables(jdbc, "mouvement", "stock", "piece", "evenement_traite");
    }

    @Test
    void reception_metLeStockAJourEtPublieLeMouvement_maisUnMessageIllisibleEstRejete() {
        Long pieceId = pieces.save(new Piece("KAFKA-1", "Pièce de test", "pièce", BigDecimal.TEN, 1L, 5, 0, 0, "A-1"))
                .getId();
        kafka.send("achat-events", "1", "illisible");
        kafka.send("achat-events", "1", EvenementsStockTest.message("ReceptionEnregistree",
                "{\"pieceId\": %d, \"commandeId\": 42, \"quantiteRecue\": 3, \"auteurId\": \"m\"}".formatted(pieceId)));

        // Le message en erreur ne bloque pas le suivant
        attendre(() -> pieces.findById(pieceId).orElseThrow().getStock().getQuantitePhysique() == 3);
        assertThat(lire("achat-events.DLT").getFirst().value()).isEqualTo("illisible");
        ConsumerRecord<String, String> mouvement = lire("stock-mouvements").getFirst();
        assertThat(mouvement.key()).isEqualTo(pieceId.toString());
        assertThat(mouvement.value()).contains("\"type\":\"MouvementEnregistre\"", "\"source\":\"stock-service\"",
                "\"typeMouvement\":\"ENTREE\"", "\"quantitePhysiqueApres\":3");
    }

    private List<ConsumerRecord<String, String>> lire(String topic) {
        Map<String, Object> reglages = KafkaTestUtils.consumerProps(broker, "lecture-" + topic, true);
        try (Consumer<String, String> lecteur = new DefaultKafkaConsumerFactory<>(reglages, new StringDeserializer(),
                new StringDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(lecteur, topic);
            List<ConsumerRecord<String, String>> messages = new ArrayList<>();
            KafkaTestUtils.getRecords(lecteur, Duration.ofSeconds(15)).forEach(messages::add);
            return messages;
        }
    }

    private static void attendre(BooleanSupplier condition) {
        long limite = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("délai dépassé").isLessThan(limite);
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
