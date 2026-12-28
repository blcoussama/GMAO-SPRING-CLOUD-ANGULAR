package ma.gmao.analytics.export;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

import ma.gmao.analytics.export.Rapport.Tableau;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;

/** PDF en A4 paysage : un tableau par partie, en-têtes répétés et pages numérotées. */
final class EcriturePdf {

    private static final Color BLEU = new Color(0x00, 0x5C, 0xBB);
    private static final Color LIGNE = new Color(0xD5, 0xD8, 0xDE);
    private static final Font TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, BLEU);
    private static final Font SOUS_TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
    private static final Font TEXTE = FontFactory.getFont(FontFactory.HELVETICA, 9);
    private static final Font COLONNE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
    private static final DateTimeFormatter EDITION = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final float MARGE = 36;
    /** La première colonne porte un libellé, les autres des nombres. */
    private static final float LARGEUR_LIBELLE = 3;

    private EcriturePdf() {
    }

    static byte[] ecrire(Rapport rapport, ZonedDateTime edition) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try (Document document = new Document(PageSize.A4.rotate(), MARGE, MARGE, MARGE, MARGE + 12)) {
            PdfWriter.getInstance(document, sortie).setPageEvent(new PiedDePage());
            document.addTitle(rapport.titre());
            document.open();
            document.add(new Paragraph(rapport.titre(), TITRE));
            document.add(new Paragraph(rapport.periode() + " · édité le " + EDITION.format(edition), TEXTE));
            for (Tableau tableau : rapport.tableaux()) {
                Paragraph titre = new Paragraph(tableau.titre(), SOUS_TITRE);
                titre.setSpacingBefore(16);
                titre.setKeepTogether(true);
                document.add(titre);
                document.add(tableau.lignes().isEmpty() ? new Paragraph("Aucune donnée sur cette période.", TEXTE)
                        : dessiner(tableau));
            }
        }
        return sortie.toByteArray();
    }

    private static PdfPTable dessiner(Tableau tableau) {
        int nbColonnes = tableau.colonnes().size();
        float[] largeurs = new float[nbColonnes];
        Arrays.fill(largeurs, 1);
        largeurs[0] = nbColonnes > 4 ? LARGEUR_LIBELLE : 1;
        PdfPTable table = new PdfPTable(largeurs);
        table.setWidthPercentage(nbColonnes > 4 ? 100 : 60);
        table.setHorizontalAlignment(Element.ALIGN_LEFT);
        table.setHeaderRows(1);
        table.setSpacingBefore(10);
        for (int i = 0; i < nbColonnes; i++) {
            // Un titre s'aligne comme les valeurs de sa colonne
            boolean nombres = !(tableau.lignes().getFirst().get(i) instanceof String);
            PdfPCell cellule = cellule(tableau.colonnes().get(i), COLONNE, nombres);
            cellule.setBackgroundColor(BLEU);
            table.addCell(cellule);
        }
        tableau.lignes().forEach(ligne -> ligne.forEach(valeur ->
                table.addCell(cellule(texte(valeur), TEXTE, !(valeur instanceof String)))));
        return table;
    }

    private static PdfPCell cellule(String texte, Font police, boolean aDroite) {
        PdfPCell cellule = new PdfPCell(new Phrase(texte, police));
        cellule.setHorizontalAlignment(aDroite ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
        cellule.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cellule.setPadding(5);
        cellule.setBorder(Rectangle.BOTTOM);
        cellule.setBorderColor(LIGNE);
        return cellule;
    }

    private static String texte(Object valeur) {
        if (valeur == null) {
            return "–";
        }
        return valeur instanceof Number nombre ? Nombres.pourLecture(nombre) : valeur.toString();
    }

    private static final class PiedDePage extends PdfPageEventHelper {

        @Override
        public void onEndPage(PdfWriter ecriture, Document document) {
            ColumnText.showTextAligned(ecriture.getDirectContent(), Element.ALIGN_RIGHT,
                    new Phrase("GMAO · page " + ecriture.getPageNumber(), TEXTE), document.right(),
                    document.bottom() - 20, 0);
        }
    }
}
