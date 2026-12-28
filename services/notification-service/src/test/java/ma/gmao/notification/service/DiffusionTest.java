package ma.gmao.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import ma.gmao.notification.client.AnnuaireKeycloak;
import ma.gmao.notification.client.AnnuaireKeycloak.Utilisateur;
import ma.gmao.notification.messaging.NotificationConsommateur;
import ma.gmao.notification.messaging.NotificationConsommateur.Demande;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/** Vraie connexion WebSocket : jeton vérifié à la connexion, et chacun ne reçoit que ses messages. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class DiffusionTest {

    @LocalServerPort
    private int port;
    @Autowired
    private NotificationConsommateur consommateur;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private JwtDecoder jetons;
    @MockitoBean
    private AnnuaireKeycloak annuaire;
    @MockitoBean
    private JavaMailSender courrier;

    private final BlockingQueue<String> recus = new LinkedBlockingQueue<>();

    @BeforeEach
    void preparer() {
        when(jetons.decode("jeton-samira"))
                .thenReturn(Jwt.withTokenValue("jeton-samira").header("alg", "none").subject("samira").build());
        when(jetons.decode("faux")).thenThrow(new BadJwtException("signature"));
        when(annuaire.utilisateurs()).thenReturn(List.of(
                new Utilisateur("samira", "samira@exemple.ma", Set.of("RESP_MAINTENANCE"))));
    }

    @AfterEach
    void nettoyer() {
        JdbcTestUtils.deleteFromTables(jdbc, "notification", "evenement_traite");
    }

    @Test
    void notificationUrgente_arriveALEcranEtParEmail_memeSiLeCourrierEchoue() throws Exception {
        doThrow(new MailSendException("serveur arrêté")).when(courrier).send(any(SimpleMailMessage.class));
        StompSession session = connecter("jeton-samira");
        session.subscribe("/user/queue/notifications", lecteur());
        Thread.sleep(300);

        prevenir(List.of("ahmed"), "Message d'un autre", false);
        prevenir(List.of(), "Panne signalée", true);

        assertThat(recus.poll(5, TimeUnit.SECONDS)).contains("Panne signalée", "\"canal\":\"EMAIL\"");
        assertThat(recus).isEmpty();
        ArgumentCaptor<SimpleMailMessage> email = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(courrier).send(email.capture());
        assertThat(email.getValue().getTo()).containsExactly("samira@exemple.ma");
        assertThat(email.getValue().getText()).isEqualTo("Panne signalée");
        assertThat(JdbcTestUtils.countRowsInTable(jdbc, "notification")).isEqualTo(2);
        session.disconnect();
    }

    @Test
    void connexion_avecUnJetonRefuse_echoue() {
        assertThatThrownBy(() -> connecter("faux")).isInstanceOf(Exception.class);
    }

    private void prevenir(List<String> ids, String texte, boolean urgente) {
        consommateur.recevoir(new Demande(UUID.randomUUID(), "TEST", ids,
                ids.isEmpty() ? "RESP_MAINTENANCE" : null, texte, urgente));
    }

    private StompSession connecter(String jeton) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new StringMessageConverter() {
            @Override
            protected boolean supportsMimeType(MessageHeaders entetes) {
                return true;
            }
        });
        StompHeaders connexion = new StompHeaders();
        connexion.add("Authorization", "Bearer " + jeton);
        return client.connectAsync("ws://localhost:" + port + "/ws/notifications", new WebSocketHttpHeaders(),
                connexion, new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
    }

    private StompFrameHandler lecteur() {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders entetes) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders entetes, Object contenu) {
                recus.add((String) contenu);
            }
        };
    }
}
