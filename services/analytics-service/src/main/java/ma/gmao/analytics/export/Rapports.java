package ma.gmao.analytics.export;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import ma.gmao.analytics.dto.IndicateursStockDto;
import ma.gmao.analytics.dto.Regroupement;
import ma.gmao.analytics.dto.TempsArretDto;
import ma.gmao.analytics.dto.TempsArretDto.Groupe;
import ma.gmao.analytics.export.Rapport.Tableau;

/** Met les indicateurs en tableaux, avec les mêmes valeurs et le même ordre qu'à l'écran. */
public final class Rapports {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> INDICATEUR = List.of("Indicateur", "Valeur");

    private Rapports() {
    }

    public static Rapport tempsArret(TempsArretDto mesures) {
        TempsArretDto.Decomposition global = mesures.global();
        Tableau synthese = new Tableau("Synthèse", INDICATEUR, List.of(
                ligne("Pannes avec arrêt", global.nbPannesAvecArret()),
                ligne("Temps d'arrêt total (h)", Nombres.heures(global.totalMinutes())),
                ligne("Part d'attente de pièce (%)", Nombres.pourcentage(global.partAttentePiece())),
                ligne("Durée moyenne d'un arrêt, MTTR (h)", Nombres.heures(global.mttrMinutes())),
                ligne("Temps moyen entre deux pannes, MTBF (h)", Nombres.heures(global.mtbfMinutes()))));

        Stream<Groupe> groupes = mesures.groupes().stream();
        if (mesures.regroupement() == Regroupement.EQUIPEMENT || mesures.regroupement() == Regroupement.ATELIER) {
            groupes = groupes.sorted(Comparator.comparingLong(Groupe::totalMinutes).reversed());
        }
        Tableau detail = new Tableau("Détail", List.of(nom(mesures.regroupement()), "Pannes", "Prise en charge (h)",
                "Diagnostic (h)", "Attente de pièce (h)", "Réparation (h)", "Total (h)", "Part d'attente (%)",
                "MTTR (h)", "MTBF (h)"),
                groupes.map(groupe -> ligne(groupe.libelle(), groupe.nbPannesAvecArret(),
                        Nombres.heures(groupe.priseEnChargeMinutes()), Nombres.heures(groupe.diagnosticMinutes()),
                        Nombres.heures(groupe.attentePieceMinutes()), Nombres.heures(groupe.reparationMinutes()),
                        Nombres.heures(groupe.totalMinutes()), Nombres.pourcentage(groupe.partAttentePiece()),
                        Nombres.heures(groupe.mttrMinutes()), Nombres.heures(groupe.mtbfMinutes()))).toList());
        return new Rapport("Temps d'arrêt", "Du " + jour(mesures.debut()) + " au " + jour(mesures.fin()),
                List.of(synthese, detail));
    }

    public static Rapport stock(IndicateursStockDto indicateurs, String debut, String fin) {
        Tableau synthese = new Tableau("Synthèse", INDICATEUR, List.of(
                ligne("Valeur du stock (DH)", montant(indicateurs.valeurStock())),
                ligne("Valeur immobilisée (DH)", montant(indicateurs.valeurImmobilisee())),
                ligne("Demandes de pièces", indicateurs.nbDemandes()),
                ligne("Ruptures", indicateurs.nbRuptures()),
                ligne("Taux de service réel (%)", Nombres.pourcentage(indicateurs.tauxServiceReel()))));
        Tableau parMois = new Tableau("Par mois", List.of("Mois", "Valeur du stock (DH)", "Demandes", "Ruptures",
                "Taux de service (%)", "Pièces consommées"),
                indicateurs.parMois().stream().map(mois -> ligne(mois.mois(), montant(mois.valeurStock()),
                        mois.nbDemandes(), mois.nbRuptures(), Nombres.pourcentage(mois.tauxServiceReel()),
                        mois.quantiteConsommee())).toList());
        Tableau matrice = new Tableau("Pièces par criticité et classe ABC",
                List.of("Criticité", "Classe", "Pièces", "Valeur du stock (DH)"),
                indicateurs.matrice().stream().map(cellule -> ligne(String.valueOf(cellule.criticite()), cellule.classeAbc(),
                        cellule.nbPieces(), montant(cellule.valeurStock()))).toList());
        return new Rapport("Indicateurs du stock", "De " + debut + " à " + fin, List.of(synthese, parMois, matrice));
    }

    private static List<Object> ligne(Object... cellules) {
        return Arrays.asList(cellules);
    }

    private static BigDecimal montant(BigDecimal valeur) {
        return valeur == null ? null : valeur.setScale(2, RoundingMode.HALF_UP);
    }

    private static String jour(LocalDate date) {
        return JOUR.format(date);
    }

    private static String nom(Regroupement regroupement) {
        return switch (regroupement) {
            case EQUIPEMENT -> "Équipement";
            case ATELIER -> "Atelier";
            case MOIS -> "Mois";
            case TRIMESTRE -> "Trimestre";
            case ANNEE -> "Année";
        };
    }
}
