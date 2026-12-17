package br.com.ifba.simulacao.fisica;

/**
 * Modelo aerodinâmico de tráfego, ar sujo (wake) e DRS conforme SRS BR-STR-02.
 */
public final class WakePhysicsModel {

    /** Limiar de intervalo para entrada na zona de turbulência aerodinâmica (1,200 s). */
    public static final long DIRTY_AIR_THRESHOLD_MILLIS = 1_200L;

    /** Limiar de ativação do DRS em Bandeira Verde (1,000 s). */
    public static final long DRS_THRESHOLD_MILLIS = 1_000L;

    /** Limiar de bloqueio severo de retorno/undercut segundo SRS UC01 Alt Flow 1B (0,800 s). */
    public static final long SEVERE_TRAFFIC_THRESHOLD_MILLIS = 800L;

    /** Fator térmico máximo de desgaste em ar sujo (+30% colado na traseira). */
    public static final double DEFAULT_WAKE_THERMAL_LAMBDA = 0.30;

    private WakePhysicsModel() {
    }

    public static boolean isInDirtyAir(long gapAheadMillis) {
        return gapAheadMillis > 0L && gapAheadMillis <= DIRTY_AIR_THRESHOLD_MILLIS;
    }

    public static boolean isDrsEligible(long gapAheadMillis, boolean drsAllowed, int completedLaps) {
        return drsAllowed && completedLaps >= 2 && gapAheadMillis > 0L && gapAheadMillis <= DRS_THRESHOLD_MILLIS;
    }

    public static boolean isSeverelyBlocked(long gapAheadMillis) {
        return gapAheadMillis > 0L && gapAheadMillis <= SEVERE_TRAFFIC_THRESHOLD_MILLIS;
    }

    /**
     * Multiplicador térmico de desgaste de pneus no ar sujo (BR-STR-02):
     * {@code K_deg_wake = 1.0 + ((1.200 - Δt) / 1.200) · 0.30}.
     */
    public static double calculateThermalWearMultiplier(long gapAheadMillis) {
        if (!isInDirtyAir(gapAheadMillis)) {
            return 1.0;
        }
        double proximity = (DIRTY_AIR_THRESHOLD_MILLIS - gapAheadMillis) / (double) DIRTY_AIR_THRESHOLD_MILLIS;
        return 1.0 + (proximity * DEFAULT_WAKE_THERMAL_LAMBDA);
    }

    /**
     * Penalidade de perda de downforce em curva causada por ar sujo (segundos/volta):
     * {@code ΔT_aero_loss = (1.0 - Δt / 1.200) · P_dirty_air}.
     */
    public static double calculateAeroLossSeconds(long gapAheadMillis, long circuitDirtyAirPenaltyMillis) {
        if (!isInDirtyAir(gapAheadMillis)) {
            return 0.0;
        }
        double proximity = 1.0 - (gapAheadMillis / (double) DIRTY_AIR_THRESHOLD_MILLIS);
        return proximity * (circuitDirtyAirPenaltyMillis / 1000.0);
    }

    /**
     * Ganho de reta do DRS quando autorizado sob Bandeira Verde (segundos/volta).
     */
    public static double calculateDrsGainSeconds(
            long gapAheadMillis, boolean drsAllowed, int completedLaps, long circuitDrsGainMillis) {
        if (!isDrsEligible(gapAheadMillis, drsAllowed, completedLaps)) {
            return 0.0;
        }
        return circuitDrsGainMillis / 1000.0;
    }
}
