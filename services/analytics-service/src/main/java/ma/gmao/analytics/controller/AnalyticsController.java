package ma.gmao.analytics.controller;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Set;

import ma.gmao.analytics.dto.FormatExport;
import ma.gmao.analytics.dto.IndicateursStockDto;
import ma.gmao.analytics.dto.Regroupement;
import ma.gmao.analytics.dto.TempsArretDto;
import ma.gmao.analytics.export.Exports;
import ma.gmao.analytics.export.Rapport;
import ma.gmao.analytics.export.Rapports;
import ma.gmao.analytics.service.IndicateursStockService;
import ma.gmao.analytics.service.TempsArretService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private static final Set<String> TOUS_LES_OT = Set.of("ROLE_RESP_MAINTENANCE", "ROLE_ADMIN");

    private final TempsArretService tempsArret;
    private final IndicateursStockService stock;

    public AnalyticsController(TempsArretService tempsArret, IndicateursStockService stock) {
        this.tempsArret = tempsArret;
        this.stock = stock;
    }

    /** Un technicien ne voit que les OT qui lui sont affectés. */
    @GetMapping("/temps-arret")
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'ADMIN')")
    public TempsArretDto lireTempsArret(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
            @RequestParam(required = false) Long equipementId,
            @RequestParam(required = false) Long atelierId,
            @RequestParam(defaultValue = "EQUIPEMENT") Regroupement regroupement,
            Authentication authentification) {
        boolean toutVoir = authentification.getAuthorities().stream()
                .anyMatch(droit -> TOUS_LES_OT.contains(droit.getAuthority()));
        return tempsArret.calculer(debut, fin, equipementId, atelierId, regroupement,
                toutVoir ? null : authentification.getName());
    }

    /** Mêmes filtres et mêmes droits que la lecture à l'écran. */
    @GetMapping("/temps-arret/export")
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'RESP_MAINTENANCE', 'ADMIN')")
    public ResponseEntity<byte[]> exporterTempsArret(
            @RequestParam FormatExport format,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
            @RequestParam(required = false) Long equipementId,
            @RequestParam(required = false) Long atelierId,
            @RequestParam(defaultValue = "EQUIPEMENT") Regroupement regroupement,
            Authentication authentification) {
        TempsArretDto mesures = lireTempsArret(debut, fin, equipementId, atelierId, regroupement, authentification);
        return Exports.telecharger(Rapports.tempsArret(mesures), format, "temps-arret-" + debut + "-" + fin);
    }

    @GetMapping("/stock/export")
    @PreAuthorize("hasAnyRole('MAGASINIER', 'RESP_MAINTENANCE', 'ADMIN')")
    public ResponseEntity<byte[]> exporterStock(@RequestParam FormatExport format, @RequestParam YearMonth debut,
                                                @RequestParam YearMonth fin) {
        Rapport rapport = Rapports.stock(stock.calculer(debut, fin), debut.toString(), fin.toString());
        return Exports.telecharger(rapport, format, "stock-" + debut + "-" + fin);
    }

    @GetMapping("/stock")
    @PreAuthorize("hasAnyRole('MAGASINIER', 'RESP_MAINTENANCE', 'ADMIN')")
    public IndicateursStockDto lireStock(@RequestParam YearMonth debut, @RequestParam YearMonth fin) {
        return stock.calculer(debut, fin);
    }
}
