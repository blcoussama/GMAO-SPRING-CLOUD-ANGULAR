package ma.gmao.achat.entity;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import org.hibernate.annotations.BatchSize;

/** Livraison totale ou partielle d'une commande. */
@Entity
public class Reception {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Commande commande;

    private Instant dateReception;

    /** Identifiant Keycloak. */
    private String auteurId;

    /** Quantité reçue de chaque pièce. */
    @ElementCollection
    @CollectionTable(name = "ligne_reception", joinColumns = @JoinColumn(name = "reception_id"))
    @MapKeyColumn(name = "piece_id")
    @Column(name = "quantite_recue")
    @BatchSize(size = 50)
    private Map<Long, Integer> quantites = new LinkedHashMap<>();

    protected Reception() {
        // Exigé par JPA
    }

    Reception(Commande commande, Map<Long, Integer> quantites, String auteurId, Instant date) {
        this.commande = commande;
        this.quantites.putAll(quantites);
        this.auteurId = auteurId;
        this.dateReception = date;
    }

    public Long getId() {
        return id;
    }

    public Instant getDateReception() {
        return dateReception;
    }

    public String getAuteurId() {
        return auteurId;
    }

    public Map<Long, Integer> getQuantites() {
        return Map.copyOf(quantites);
    }
}
