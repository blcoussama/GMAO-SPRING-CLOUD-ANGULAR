package ma.gmao.maintenance.dto;

/** Panne signalée et OT créé automatiquement. */
public record SignalementDto(PanneDto panne, OtResumeDto ot) {
}
