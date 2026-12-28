package ma.gmao.analytics.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.gmao.analytics.dto.Regroupement;
import ma.gmao.analytics.dto.TempsArretDto;
import ma.gmao.analytics.dto.TempsArretDto.Decomposition;
import ma.gmao.analytics.dto.TempsArretDto.Fait;
import ma.gmao.analytics.dto.TempsArretDto.Groupe;
import ma.gmao.analytics.entity.EquipementConnu;
import ma.gmao.analytics.entity.Etape;
import ma.gmao.analytics.entity.FaitTempsArret;
import ma.gmao.analytics.exception.MetierException;
import ma.gmao.analytics.repository.FaitTempsArretRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Temps d'arrêt par étape, part d'attente de pièce, MTTR et MTBF. */
@Service
public class TempsArretService {

    /** Équipement dont le service n'a jamais donné la fiche. */
    private static final long ATELIER_INCONNU = 0;

    private final FaitTempsArretRepository faits;
    private final ReferentielService referentiel;

    public TempsArretService(FaitTempsArretRepository faits, ReferentielService referentiel) {
        this.faits = faits;
        this.referentiel = referentiel;
    }

    /** technicienId : limite aux OT qui lui sont affectés ; null pour un responsable ou un administrateur. */
    @Transactional
    public TempsArretDto calculer(LocalDate debut, LocalDate fin, Long equipementId, Long atelierId,
                                  Regroupement regroupement, String technicienId) {
        if (debut.isAfter(fin)) {
            throw MetierException.periodeInvalide();
        }
        Map<Long, EquipementConnu> equipements = referentiel.equipements().stream()
                .collect(Collectors.toMap(EquipementConnu::getId, Function.identity()));
        Instant maintenant = Instant.now();
        List<Fait> ots = faits.mesurables(Periodes.debut(debut), Periodes.debut(fin.plusDays(1))).stream()
                .filter(fait -> technicienId == null || fait.getTechnicienIds().contains(technicienId))
                .map(fait -> versDto(fait, equipements, maintenant))
                .filter(fait -> equipementId == null || fait.equipementId().equals(equipementId))
                .filter(fait -> atelierId == null || fait.atelierId().equals(atelierId))
                .toList();

        long nbEquipements = equipements.values().stream()
                .filter(equipement -> equipementId == null ? !equipement.isArchive()
                        : equipement.getId().equals(equipementId))
                .filter(equipement -> atelierId == null || equipement.getAtelierId().equals(atelierId))
                .count();
        return new TempsArretDto(debut, fin, regroupement, mesurer(ots, minutes(debut, fin) * nbEquipements),
                grouper(ots, regroupement, debut, fin, equipements, nbEquipements), ots);
    }

    private static Fait versDto(FaitTempsArret fait, Map<Long, EquipementConnu> equipements, Instant maintenant) {
        EquipementConnu equipement = equipements.get(fait.getEquipementId());
        long priseEnCharge = fait.minutes(Etape.PRISE_EN_CHARGE, maintenant);
        long diagnostic = fait.minutes(Etape.DIAGNOSTIC, maintenant);
        long attente = fait.minutes(Etape.ATTENTE_PIECE, maintenant);
        long reparation = fait.minutes(Etape.REPARATION, maintenant);
        return new Fait(fait.getOtId(), fait.getEquipementId(),
                equipement == null ? ATELIER_INCONNU : equipement.getAtelierId(), Periodes.jour(fait.getDebut()),
                priseEnCharge, diagnostic, attente, reparation, priseEnCharge + diagnostic + attente + reparation,
                fait.isTermine());
    }

    private static List<Groupe> grouper(List<Fait> ots, Regroupement regroupement, LocalDate debut, LocalDate fin,
                                        Map<Long, EquipementConnu> equipements, long nbEquipements) {
        Map<String, List<Fait>> groupes = ots.stream().collect(
                Collectors.groupingBy(fait -> cle(fait, regroupement), TreeMap::new, Collectors.toList()));
        return groupes.entrySet().stream().map(groupe -> {
            List<Fait> faits = groupe.getValue();
            Fait premier = faits.getFirst();
            long ouverture = switch (regroupement) {
                case EQUIPEMENT -> minutes(debut, fin);
                case ATELIER -> minutes(debut, fin) * equipements.values().stream()
                        .filter(equipement -> !equipement.isArchive())
                        .filter(equipement -> equipement.getAtelierId().equals(premier.atelierId())).count();
                default -> minutesDuGroupe(premier.date(), regroupement, debut, fin) * nbEquipements;
            };
            return Groupe.de(groupe.getKey(), libelle(groupe.getKey(), premier, regroupement, equipements),
                    mesurer(faits, ouverture));
        }).toList();
    }

    private static String cle(Fait fait, Regroupement regroupement) {
        LocalDate date = fait.date();
        return switch (regroupement) {
            case EQUIPEMENT -> fait.equipementId().toString();
            case ATELIER -> fait.atelierId().toString();
            case MOIS -> YearMonth.from(date).toString();
            case TRIMESTRE -> date.getYear() + "-T" + trimestre(date);
            case ANNEE -> String.valueOf(date.getYear());
        };
    }

    private static String libelle(String cle, Fait fait, Regroupement regroupement,
                                  Map<Long, EquipementConnu> equipements) {
        EquipementConnu equipement = equipements.get(fait.equipementId());
        return switch (regroupement) {
            case EQUIPEMENT -> equipement == null ? "Équipement n° " + cle : equipement.getLibelle();
            case ATELIER -> equipement == null ? "Atelier inconnu" : equipement.getAtelierNom();
            default -> cle;
        };
    }

    /** Durée du mois, du trimestre ou de l'année, limitée à la période demandée. */
    private static long minutesDuGroupe(LocalDate date, Regroupement regroupement, LocalDate debut, LocalDate fin) {
        LocalDate premier = switch (regroupement) {
            case MOIS -> date.withDayOfMonth(1);
            case TRIMESTRE -> LocalDate.of(date.getYear(), 3 * trimestre(date) - 2, 1);
            default -> date.withDayOfYear(1);
        };
        LocalDate dernier = switch (regroupement) {
            case MOIS -> premier.plusMonths(1).minusDays(1);
            case TRIMESTRE -> premier.plusMonths(3).minusDays(1);
            default -> premier.plusYears(1).minusDays(1);
        };
        return minutes(premier.isBefore(debut) ? debut : premier, dernier.isAfter(fin) ? fin : dernier);
    }

    private static int trimestre(LocalDate date) {
        return (date.getMonthValue() + 2) / 3;
    }

    private static long minutes(LocalDate debut, LocalDate fin) {
        return Duration.between(Periodes.debut(debut), Periodes.debut(fin.plusDays(1))).toMinutes();
    }

    /** ouverture : durée de la période, multipliée par le nombre d'équipements du groupe. */
    static Decomposition mesurer(List<Fait> faits, long ouverture) {
        int pannes = faits.size();
        long attente = faits.stream().mapToLong(Fait::attentePieceMinutes).sum();
        long total = faits.stream().mapToLong(Fait::totalMinutes).sum();
        return new Decomposition(pannes,
                faits.stream().mapToLong(Fait::priseEnChargeMinutes).sum(),
                faits.stream().mapToLong(Fait::diagnosticMinutes).sum(), attente,
                faits.stream().mapToLong(Fait::reparationMinutes).sum(), total,
                total == 0 ? null : (double) attente / total,
                pannes == 0 ? null : Math.round((double) total / pannes),
                pannes == 0 ? null : Math.max(0, Math.round((double) (ouverture - total) / pannes)));
    }
}
