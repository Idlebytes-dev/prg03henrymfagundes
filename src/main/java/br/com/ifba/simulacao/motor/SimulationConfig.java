package br.com.ifba.simulacao.motor;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Configuração completa e imutável para inicialização e reinício determinístico de uma corrida.
 */
public record SimulationConfig(
        CircuitProfile circuit,
        String scenarioId,
        String scenarioName,
        int completedLaps,
        int targetCarNumber,
        int rivalCarNumber,
        TireCompound targetCompound,
        int targetTireAgeLaps,
        Set<TireCompound> targetPriorCompounds,
        double targetFuelKg,
        long targetGapToAheadMillis,
        long rivalGapToTargetMillis,
        FlagStatus initialFlag,
        int initialNeutralizationLaps,
        long customServiceMillis,
        double wearMultiplierOverride,
        boolean cleanAirReferenceMode,
        double playbackSpeedMultiplier,
        GridLayoutProfile gridLayoutProfile
) {
    /** Padrões determinísticos de distribuição de pelotão para os 20 carros. */
    public enum GridLayoutProfile {
        CLEAN_AIR_REFERENCE,
        STANDARD_RACE,
        UNDERCUT_BATTLE,
        TRAFFIC_TRAIN_BEHIND,
        LATE_STINT_PRESSURE
    }

    public SimulationConfig {
        Objects.requireNonNull(circuit, "circuit é obrigatório");
        Objects.requireNonNull(scenarioId, "scenarioId é obrigatório");
        Objects.requireNonNull(scenarioName, "scenarioName é obrigatório");
        Objects.requireNonNull(targetCompound, "targetCompound é obrigatório");
        Objects.requireNonNull(initialFlag, "initialFlag é obrigatório");
        Objects.requireNonNull(gridLayoutProfile, "gridLayoutProfile é obrigatório");

        EnumSet<TireCompound> copyPrior = EnumSet.noneOf(TireCompound.class);
        if (targetPriorCompounds != null) {
            copyPrior.addAll(targetPriorCompounds);
        }
        targetPriorCompounds = Collections.unmodifiableSet(copyPrior);
    }

    public int remainingLaps() {
        return Math.max(0, circuit.totalLaps() - completedLaps);
    }

    public double effectiveWearMultiplier() {
        return wearMultiplierOverride > 0.0 ? wearMultiplierOverride : circuit.abrasivenessFactor();
    }

    /**
     * Retorna cópia da configuração adaptada para outro circuito preservando
     * uma distância restante válida (ex.: 10 voltas restantes ao alternar Interlagos → Marina Bay).
     */
    public SimulationConfig withCircuitPreservingRemainingLaps(CircuitProfile newCircuit) {
        Objects.requireNonNull(newCircuit, "newCircuit é obrigatório");
        int desiredRemaining = Math.max(1, Math.min(remainingLaps(), newCircuit.totalLaps()));
        int adjustedCompleted = Math.max(0, newCircuit.totalLaps() - desiredRemaining);
        return new SimulationConfig(
                newCircuit,
                scenarioId,
                scenarioName,
                adjustedCompleted,
                targetCarNumber,
                rivalCarNumber,
                targetCompound,
                targetTireAgeLaps,
                targetPriorCompounds,
                targetFuelKg,
                targetGapToAheadMillis,
                rivalGapToTargetMillis,
                initialFlag,
                initialNeutralizationLaps,
                newCircuit.baselineServiceMillis(),
                wearMultiplierOverride,
                cleanAirReferenceMode,
                playbackSpeedMultiplier,
                gridLayoutProfile
        );
    }
}
