package br.com.ifba.simulacao.pneu;

import java.util.Objects;

/**
 * Fábrica stateless das estratégias de degradação de pneus (zero alocação em hot-path).
 */
public final class TireStrategyFactory {

    private static final TireDegradationStrategy SOFT = new SoftCompoundStrategy();
    private static final TireDegradationStrategy MEDIUM = new MediumCompoundStrategy();
    private static final TireDegradationStrategy HARD = new HardCompoundStrategy();

    private TireStrategyFactory() {
    }

    public static TireDegradationStrategy forCompound(TireCompound compound) {
        Objects.requireNonNull(compound, "composto de pneu é obrigatório");
        return switch (compound) {
            case SOFT -> SOFT;
            case MEDIUM -> MEDIUM;
            case HARD -> HARD;
        };
    }
}
