package ma.gmao.analytics.export;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

import ma.gmao.analytics.export.Rapport.Tableau;

/** CSV lu directement par un Excel français : point-virgule, virgule décimale, et marque UTF-8 pour les accents. */
final class EcritureCsv {

    private static final String MARQUE_UTF8 = "\ufeff";
    private static final String FIN_DE_LIGNE = "\r\n";

    private EcritureCsv() {
    }

    static byte[] ecrire(Rapport rapport) {
        StringBuilder csv = new StringBuilder(MARQUE_UTF8);
        ajouter(csv, List.of(rapport.titre(), rapport.periode()));
        for (Tableau tableau : rapport.tableaux()) {
            csv.append(FIN_DE_LIGNE);
            ajouter(csv, List.of(tableau.titre()));
            ajouter(csv, tableau.colonnes());
            tableau.lignes().forEach(ligne -> ajouter(csv, ligne));
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void ajouter(StringBuilder csv, List<?> cellules) {
        csv.append(cellules.stream().map(EcritureCsv::cellule).collect(Collectors.joining(";"))).append(FIN_DE_LIGNE);
    }

    private static String cellule(Object valeur) {
        if (valeur == null) {
            return "";
        }
        if (valeur instanceof Number nombre) {
            return Nombres.pourTableur(nombre);
        }
        String texte = valeur.toString();
        // Un texte saisi par un utilisateur ne doit pas être exécuté comme une formule par le tableur
        if (!texte.isEmpty() && "=+-@\t\r".indexOf(texte.charAt(0)) >= 0) {
            texte = "'" + texte;
        }
        return texte.matches("(?s).*[;\"\r\n].*") ? '"' + texte.replace("\"", "\"\"") + '"' : texte;
    }
}
