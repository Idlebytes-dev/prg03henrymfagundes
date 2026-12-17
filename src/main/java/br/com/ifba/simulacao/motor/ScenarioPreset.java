package br.com.ifba.simulacao.motor;

import java.util.Objects;

/**
 * Cenário pré-definido e reproduzível para demonstração e análise de estratégia.
 */
public record ScenarioPreset(
        String id,
        String titlePtBr,
        String categoryBadgePtBr,
        String shortSummaryPtBr,
        String expectedInsightPtBr,
        SimulationConfig defaultConfig
) {
    public ScenarioPreset {
        Objects.requireNonNull(id, "id do cenário é obrigatório");
        Objects.requireNonNull(titlePtBr, "título é obrigatório");
        Objects.requireNonNull(categoryBadgePtBr, "categoria é obrigatória");
        Objects.requireNonNull(shortSummaryPtBr, "resumo é obrigatório");
        Objects.requireNonNull(expectedInsightPtBr, "insight é obrigatório");
        Objects.requireNonNull(defaultConfig, "configuração padrão é obrigatória");
    }
}
