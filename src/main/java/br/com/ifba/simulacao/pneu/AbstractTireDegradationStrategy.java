package br.com.ifba.simulacao.pneu;

/**
 * Implementação base das equações de degradação não-linear da regra BR-STR-03 do SRS:
 * {@code ΔT_deg(a) = (α·a + β·a² + Ω_cliff(a)) · wearMultiplier}.
 */
public abstract class AbstractTireDegradationStrategy implements TireDegradationStrategy {

    /** Penalidade de aquecimento de +0,600 s aplicada uma única vez no primeiro giro de um jogo novo. */
    public static final double DEFAULT_WARMUP_PENALTY_SECONDS = 0.600;

    @Override
    public double getWarmupPenaltySeconds() {
        return DEFAULT_WARMUP_PENALTY_SECONDS;
    }

    @Override
    public double calculateLapDegradationSeconds(int lapStartAge, double wearMultiplier) {
        if (lapStartAge < 0) {
            throw new IllegalArgumentException("Idade do pneu não pode ser negativa: " + lapStartAge);
        }
        if (wearMultiplier < 0.0) {
            throw new IllegalArgumentException("Multiplicador de desgaste não pode ser negativo.");
        }
        double age = lapStartAge;
        double baseWear = (getLinearAlpha() * age) + (getQuadraticBeta() * age * age);
        double cliffPenalty = 0.0;
        if (lapStartAge >= getCliffLap()) {
            double rawCliff = getCliffGamma() * Math.exp(getCliffKappa() * (lapStartAge - getCliffLap()));
            cliffPenalty = Math.min(8.0, rawCliff);
        }
        return (baseWear + cliffPenalty) * wearMultiplier;
    }

    @Override
    public double calculateLapDeltaSeconds(int lapStartAge, double wearMultiplier, boolean applyWarmup) {
        double delta = getBasePaceOffsetSeconds()
                + calculateLapDegradationSeconds(lapStartAge, wearMultiplier);
        if (applyWarmup && lapStartAge == 0) {
            delta += getWarmupPenaltySeconds();
        }
        return delta;
    }
}
