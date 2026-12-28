package ma.gmao.stock.entity;

import java.math.BigDecimal;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Pièce de rechange du catalogue. Seules les colonnes modifiées sont mises à jour : une modification du
 * catalogue n'écrase pas des seuils changés au même moment.
 */
@Entity
@DynamicUpdate
public class Piece {

    /** Pièce présente dans aucune nomenclature : criticité secondaire. */
    private static final int CRITICITE_INITIALE = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String reference;

    private String designation;

    private String unite;

    /** En DH. */
    private BigDecimal prixUnitaire;

    /** Fournisseur principal (Achat Service). */
    private Long fournisseurId;

    /** Délai d'approvisionnement, en jours. */
    private int delaiAppro;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private ClasseAbc classeAbc;

    /** 1 = critique, 2 = importante, 3 = secondaire. */
    private int criticite;

    private int stockMin;

    private int stockMax;

    /** Seuils verrouillés : le calcul mensuel ne les modifie pas. */
    private boolean seuilsVerrouilles;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private EtatDormance etatDormance;

    /** Créé avec la pièce ; ses quantités ne changent que par des mouvements. */
    @OneToOne(mappedBy = "piece", cascade = CascadeType.PERSIST, optional = false)
    private Stock stock;

    protected Piece() {
        // Exigé par JPA
    }

    /** Nouvelle pièce : jamais consommée (classe C), active, avec un stock vide à l'emplacement donné. */
    public Piece(String reference, String designation, String unite, BigDecimal prixUnitaire, Long fournisseurId,
                 int delaiAppro, int stockMin, int stockMax, String emplacement) {
        modifier(reference, designation, unite, prixUnitaire, fournisseurId, delaiAppro);
        this.classeAbc = ClasseAbc.C;
        this.criticite = CRITICITE_INITIALE;
        this.stockMin = stockMin;
        this.stockMax = stockMax;
        this.seuilsVerrouilles = false;
        this.etatDormance = EtatDormance.ACTIVE;
        this.stock = new Stock(this, emplacement);
    }

    /** Remplace les données du catalogue ; les seuils et les quantités ne changent pas. */
    public final void modifier(String reference, String designation, String unite, BigDecimal prixUnitaire,
                               Long fournisseurId, int delaiAppro) {
        this.reference = reference;
        this.designation = designation;
        this.unite = unite;
        this.prixUnitaire = prixUnitaire;
        this.fournisseurId = fournisseurId;
        this.delaiAppro = delaiAppro;
    }

    /** La pièce n'est plus rachetée : seuils à 0, et le calcul mensuel ne les relèvera pas. */
    public void nePlusRacheter() {
        this.stockMin = 0;
        this.stockMax = 0;
        this.seuilsVerrouilles = true;
    }

    public void fixerSeuils(int stockMin, int stockMax, boolean verrouilles) {
        this.stockMin = stockMin;
        this.stockMax = stockMax;
        this.seuilsVerrouilles = verrouilles;
    }

    /** Résultat du calcul mensuel, enregistré même si les seuils sont verrouillés. */
    public void classer(ClasseAbc classeAbc, int criticite, EtatDormance etatDormance) {
        this.classeAbc = classeAbc;
        this.criticite = criticite;
        this.etatDormance = etatDormance;
    }

    /** Une pièce stratégique n'est pas dormante : elle n'est pas proposée à la réduction. */
    public boolean estDormante() {
        return etatDormance == EtatDormance.DORMANTE;
    }

    public boolean estSousSeuilMin() {
        return stock.getQuantiteDisponible() <= stockMin;
    }

    public BigDecimal getValeurStock() {
        return prixUnitaire.multiply(BigDecimal.valueOf(stock.getQuantitePhysique()));
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public String getDesignation() {
        return designation;
    }

    public String getUnite() {
        return unite;
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }

    public Long getFournisseurId() {
        return fournisseurId;
    }

    public int getDelaiAppro() {
        return delaiAppro;
    }

    public ClasseAbc getClasseAbc() {
        return classeAbc;
    }

    public int getCriticite() {
        return criticite;
    }

    public int getStockMin() {
        return stockMin;
    }

    public int getStockMax() {
        return stockMax;
    }

    public boolean isSeuilsVerrouilles() {
        return seuilsVerrouilles;
    }

    public EtatDormance getEtatDormance() {
        return etatDormance;
    }

    public Stock getStock() {
        return stock;
    }
}
