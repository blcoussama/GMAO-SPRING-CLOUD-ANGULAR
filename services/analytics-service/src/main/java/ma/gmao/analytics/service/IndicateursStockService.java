package ma.gmao.analytics.service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import ma.gmao.analytics.dto.IndicateursStockDto;
import ma.gmao.analytics.dto.IndicateursStockDto.Cellule;
import ma.gmao.analytics.dto.IndicateursStockDto.Classe;
import ma.gmao.analytics.dto.IndicateursStockDto.Mois;
import ma.gmao.analytics.entity.FaitStock;
import ma.gmao.analytics.entity.PieceConnue;
import ma.gmao.analytics.exception.MetierException;
import ma.gmao.analytics.repository.FaitStockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Valeur du stock, ruptures, taux de service réel et répartition des pièces. */
@Service
public class IndicateursStockService {

    private static final List<String> CLASSES = List.of("A", "B", "C");

    private final FaitStockRepository faits;
    private final ReferentielService referentiel;

    public IndicateursStockService(FaitStockRepository faits, ReferentielService referentiel) {
        this.faits = faits;
        this.referentiel = referentiel;
    }

    @Transactional
    public IndicateursStockDto calculer(YearMonth debut, YearMonth fin) {
        if (debut.isAfter(fin)) {
            throw MetierException.periodeInvalide();
        }
        ReferentielService.Pieces pieces = referentiel.pieces();
        List<Mois> parMois = parMois(debut, fin);
        int demandes = parMois.stream().mapToInt(Mois::nbDemandes).sum();
        int ruptures = parMois.stream().mapToInt(Mois::nbRuptures).sum();
        return new IndicateursStockDto(
                valeur(pieces.liste(), piece -> true),
                valeur(pieces.liste(), PieceConnue::estDormante),
                demandes, ruptures, tauxDeService(demandes, ruptures),
                CLASSES.stream().map(classe -> {
                    Predicate<PieceConnue> filtre = piece -> piece.getClasseAbc().equals(classe);
                    return new Classe(classe, compter(pieces.liste(), filtre), valeur(pieces.liste(), filtre));
                }).toList(),
                IntStream.rangeClosed(1, 3).boxed().flatMap(criticite -> CLASSES.stream().map(classe -> {
                    Predicate<PieceConnue> filtre = piece -> piece.getCriticite() == criticite
                            && piece.getClasseAbc().equals(classe);
                    return new Cellule(criticite, classe, compter(pieces.liste(), filtre),
                            valeur(pieces.liste(), filtre));
                })).toList(),
                parMois, pieces.aJour());
    }

    /** Une pièce sans mouvement dans le mois garde la valeur de son dernier mouvement. */
    private List<Mois> parMois(YearMonth debut, YearMonth fin) {
        Map<YearMonth, List<FaitStock>> faitsParMois = faits.findByMoisLessThanEqualOrderByMois(fin).stream()
                .collect(Collectors.groupingBy(FaitStock::getMois));
        Map<Long, BigDecimal> valeurs = new HashMap<>();
        faitsParMois.keySet().stream().filter(mois -> mois.isBefore(debut)).sorted()
                .forEach(mois -> retenirValeurs(faitsParMois.get(mois), valeurs));

        List<Mois> resultat = new ArrayList<>();
        Stream.iterate(debut, mois -> !mois.isAfter(fin), mois -> mois.plusMonths(1)).forEach(mois -> {
            List<FaitStock> duMois = faitsParMois.getOrDefault(mois, List.of());
            retenirValeurs(duMois, valeurs);
            int demandes = duMois.stream().mapToInt(FaitStock::getNbDemandes).sum();
            int ruptures = duMois.stream().mapToInt(FaitStock::getNbRuptures).sum();
            resultat.add(new Mois(mois.toString(), valeurs.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add),
                    demandes, ruptures, tauxDeService(demandes, ruptures),
                    duMois.stream().mapToInt(FaitStock::getQuantiteConsommee).sum()));
        });
        return resultat;
    }

    private static void retenirValeurs(List<FaitStock> duMois, Map<Long, BigDecimal> valeurs) {
        duMois.stream().filter(fait -> fait.getValeurStock() != null)
                .forEach(fait -> valeurs.put(fait.getPieceId(), fait.getValeurStock()));
    }

    private static Double tauxDeService(int demandes, int ruptures) {
        return demandes == 0 ? null : (double) (demandes - ruptures) / demandes;
    }

    private static int compter(List<PieceConnue> pieces, Predicate<PieceConnue> filtre) {
        return (int) pieces.stream().filter(filtre).count();
    }

    private static BigDecimal valeur(List<PieceConnue> pieces, Predicate<PieceConnue> filtre) {
        return pieces.stream().filter(filtre).map(PieceConnue::getValeurStock)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
