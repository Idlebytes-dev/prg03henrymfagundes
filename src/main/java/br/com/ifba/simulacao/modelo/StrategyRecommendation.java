package br.com.ifba.simulacao.modelo;

import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.List;
import java.util.Objects;

/**
 * Recomendação estratégica completa produzida pelo {@code RaceStrategyOptimizer}.
 */
public record StrategyRecommendation(
        CallType callType,
        String headlinePtBr,
        TireCompound recommendedCompound,
        int recommendedPitLap,
        int pitWindowStartLap,
        int pitWindowEndLap,
        long expectedGainMillis,
        boolean stayOutLegal,
        RiskLevel riskLevel,
        String explanationPtBr,
        String mathBreakdownPtBr,
        List<StrategyOption> allOptions,
        StrategyOption bestOption,
        StrategyOption stayOutOption,
        UndercutOvercutAnalysis undercutOvercut,
        List<String> alerts,
        long computationTimeMicros
) {
    public enum CallType {
        BOX_THIS_LAP("BOX NESTA VOLTA"),
        PIT_WINDOW_OPEN("JANELA DE BOX ABERTA"),
        STAY_OUT("FICAR NA PISTA"),
        RED_FLAG_SUSPENDED("CORRIDA SUSPENSA"),
        RACE_FINISHED("BANDEIRA QUADRICULADA");

        private final String tituloPtBr;

        CallType(String tituloPtBr) {
            this.tituloPtBr = tituloPtBr;
        }

        public String getTituloPtBr() {
            return tituloPtBr;
        }
    }

    public enum RiskLevel {
        BAIXO("BAIXO"),
        MODERADO("MODERADO"),
        ALTO("ALTO"),
        CRITICO("CRÍTICO");

        private final String rotuloPtBr;

        RiskLevel(String rotuloPtBr) {
            this.rotuloPtBr = rotuloPtBr;
        }

        public String getRotuloPtBr() {
            return rotuloPtBr;
        }
    }

    public StrategyRecommendation {
        Objects.requireNonNull(callType, "callType é obrigatório");
        Objects.requireNonNull(headlinePtBr, "headlinePtBr é obrigatório");
        Objects.requireNonNull(riskLevel, "riskLevel é obrigatório");
        Objects.requireNonNull(explanationPtBr, "explanationPtBr é obrigatório");
        Objects.requireNonNull(mathBreakdownPtBr, "mathBreakdownPtBr é obrigatório");
        allOptions = allOptions == null ? List.of() : List.copyOf(allOptions);
        alerts = alerts == null ? List.of() : List.copyOf(alerts);
    }
}
