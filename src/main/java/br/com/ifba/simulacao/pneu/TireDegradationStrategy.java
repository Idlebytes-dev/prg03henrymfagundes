package br.com.ifba.simulacao.pneu;

/**
 * Padrão GoF Strategy para modelagem de degradação não-linear de pneus (SRS BR-STR-03).
 *
 * <p>Permite trocar o composto em tempo de execução sem recriar a entidade de carro,
 * calculando desgaste quadrático, aquecimento inicial e queda exponencial no cliff.</p>
 */
public interface TireDegradationStrategy {

    TireCompound getCompound();

    /** Diferença de ritmo base do composto em segundos por volta relativa ao Médio (0,000 s). */
    double getBasePaceOffsetSeconds();

    /** Coeficiente linear de desgaste (alpha_C). */
    double getLinearAlpha();

    /** Coeficiente quadrático de curvatura (beta_C). */
    double getQuadraticBeta();

    /** Limiar de voltas para início do cliff térmico (L_cliff). */
    int getCliffLap();

    /** Amplitude inicial da penalidade exponencial de cliff (gamma_C). */
    double getCliffGamma();

    /** Taxa de crescimento exponencial após o cliff (kappa_C). */
    double getCliffKappa();

    /** Penalidade única de aquecimento na primeira volta de um jogo novo (idade 0). */
    double getWarmupPenaltySeconds();

    /**
     * Calcula apenas a parcela de degradação térmica/mecânica em segundos para
     * uma volta iniciada com {@code lapStartAge} voltas acumuladas no pneu.
     */
    double calculateLapDegradationSeconds(int lapStartAge, double wearMultiplier);

    /**
     * Calcula o delta total de ritmo da volta em segundos (offset do composto +
     * degradação + aquecimento opcional na volta de saída).
     */
    double calculateLapDeltaSeconds(int lapStartAge, double wearMultiplier, boolean applyWarmup);

    /**
     * Indica se o pneu atingiu ou ultrapassou o limiar de cliff térmico.
     */
    default boolean isAtOrPastCliff(int lapStartAge) {
        return lapStartAge >= getCliffLap();
    }
}
