package ma.gmao.equipement.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Atelier d'un site de l'usine : il regroupe des équipements. */
@Entity
public class Atelier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nom;

    private String site;

    protected Atelier() {
        // Exigé par JPA
    }

    public Atelier(String nom, String site) {
        this.nom = nom;
        this.site = site;
    }

    public Long getId() {
        return id;
    }

    public String getNom() {
        return nom;
    }

    public String getSite() {
        return site;
    }
}
