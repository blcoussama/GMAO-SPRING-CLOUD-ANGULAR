package ma.gmao.achat.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Fournisseur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String raisonSociale;

    private String email;

    /** Délai moyen de livraison, en jours. */
    private int delaiMoyen;

    protected Fournisseur() {
        // Exigé par JPA
    }

    public Fournisseur(String raisonSociale, String email, int delaiMoyen) {
        modifier(raisonSociale, email, delaiMoyen);
    }

    public final void modifier(String raisonSociale, String email, int delaiMoyen) {
        this.raisonSociale = raisonSociale;
        this.email = email;
        this.delaiMoyen = delaiMoyen;
    }

    public Long getId() {
        return id;
    }

    public String getRaisonSociale() {
        return raisonSociale;
    }

    public String getEmail() {
        return email;
    }

    public int getDelaiMoyen() {
        return delaiMoyen;
    }
}
