package br.com.ifba.simulacao.modelo;

import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.Objects;

/**
 * Análise comparativa de Undercut vs Overcut contra um rival direto em distância igual.
 */
public record UndercutOvercutAnalysis(
        String targetDriverCode,
        String rivalDriverCode,
        long currentGapMillis,
        TireCompound evaluatedCompound,
        long undercutDeltaMillis,
        long undercutProjectedGapAfterMillis,
        boolean undercutOvertakesRival,
        int undercutConfidencePercent,
        long overcutDeltaMillis,
        long overcutProjectedGapAfterMillis,
        boolean overcutOvertakesRival,
        int overcutConfidencePercent,
        String recommendedTacticPtBr,
        boolean trafficCompromised,
        String trafficBlockingCarCode,
        int comparisonLap,
        String explanationPtBr
) {
    public UndercutOvercutAnalysis {
        Objects.requireNonNull(targetDriverCode, "targetDriverCode é obrigatório");
        Objects.requireNonNull(rivalDriverCode, "rivalDriverCode é obrigatório");
        Objects.requireNonNull(evaluatedCompound, "evaluatedCompound é obrigatório");
        Objects.requireNonNull(recommendedTacticPtBr, "recommendedTacticPtBr é obrigatório");
        Objects.requireNonNull(explanationPtBr, "explanationPtBr é obrigatório");
    }
}
