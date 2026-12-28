package ma.gmao.batch.calcul;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import ma.gmao.batch.entity.ClasseAbc;
import ma.gmao.batch.entity.Parametre;

/** Paramètres du calcul, lus une fois au début de chaque job. */
public record Reglages(int periodeMois, int historiqueMinimumMois, double limiteA, double limiteB,
                       Map<String, Double> matrice, int periodeRevueJours, int dormanceMois,
                       int rotationLenteMaxSorties) {

    private static final String MATRICE = "matrice.z.";

    public static Reglages de(List<Parametre> parametres) {
        Map<String, String> valeurs = parametres.stream()
                .collect(Collectors.toMap(Parametre::getCle, Parametre::getValeur));
        return new Reglages(
                Integer.parseInt(valeurs.get("calcul.periode-mois")),
                Integer.parseInt(valeurs.get("calcul.historique-minimum-mois")),
                Double.parseDouble(valeurs.get("abc.limite-a")),
                Double.parseDouble(valeurs.get("abc.limite-b")),
                valeurs.entrySet().stream().filter(valeur -> valeur.getKey().startsWith(MATRICE))
                        .collect(Collectors.toMap(valeur -> valeur.getKey().substring(MATRICE.length()),
                                valeur -> Double.parseDouble(valeur.getValue()))),
                Integer.parseInt(valeurs.get("seuils.periode-revue-jours")),
                Integer.parseInt(valeurs.get("dormance.duree-mois")),
                Integer.parseInt(valeurs.get("dormance.rotation-lente-max-sorties")));
    }

    /** Coefficient de la matrice criticité × classe ABC. */
    public double coefficientZ(int criticite, ClasseAbc classe) {
        return matrice.get(criticite + "." + classe);
    }
}
