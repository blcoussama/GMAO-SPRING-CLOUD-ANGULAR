package ma.gmao.analytics.export;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import ma.gmao.analytics.dto.FormatExport;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/** Transforme un rapport en fichier à télécharger. */
public final class Exports {

    private static final ZoneId MAROC = ZoneId.of("Africa/Casablanca");

    private Exports() {
    }

    public static ResponseEntity<byte[]> telecharger(Rapport rapport, FormatExport format, String nom) {
        byte[] contenu = switch (format) {
            case CSV -> EcritureCsv.ecrire(rapport);
            case PDF -> EcriturePdf.ecrire(rapport, ZonedDateTime.now(MAROC));
        };
        return ResponseEntity.ok()
                .contentType(format.getType())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(nom + "." + format.getExtension()).build().toString())
                .body(contenu);
    }
}
