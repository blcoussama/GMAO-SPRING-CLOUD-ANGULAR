package ma.gmao.analytics.dto;

import org.springframework.http.MediaType;

/** CSV pour un tableur, PDF pour l'impression et l'envoi. */
public enum FormatExport {

    CSV("text/csv;charset=UTF-8"),
    PDF(MediaType.APPLICATION_PDF_VALUE);

    private final MediaType type;

    FormatExport(String type) {
        this.type = MediaType.parseMediaType(type);
    }

    public MediaType getType() {
        return type;
    }

    public String getExtension() {
        return name().toLowerCase();
    }
}
