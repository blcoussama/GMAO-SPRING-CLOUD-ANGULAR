package ma.gmao.eureka;

import static org.assertj.core.api.Assertions.assertThat;

import com.netflix.eureka.registry.PeerAwareInstanceRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Démarre Eureka Server (sans Config Server) et vérifie que l'annuaire est en place.
 */
@SpringBootTest
class EurekaServerApplicationTest {

    @Autowired
    private PeerAwareInstanceRegistry annuaire;

    @Test
    void demarrage_sansConfigServer_creeLAnnuaireDesServices() {
        assertThat(annuaire).isNotNull();
    }
}
