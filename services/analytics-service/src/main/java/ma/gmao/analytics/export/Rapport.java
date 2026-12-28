package ma.gmao.analytics.export;

import java.util.List;

/** Contenu d'un export, indépendant de son format. Une cellule est un texte, un nombre, ou null (sans objet). */
public record Rapport(String titre, String periode, List<Tableau> tableaux) {

    public record Tableau(String titre, List<String> colonnes, List<List<Object>> lignes) {
    }
}
