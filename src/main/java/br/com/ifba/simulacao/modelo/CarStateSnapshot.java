package br.com.ifba.simulacao.modelo;

import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Snapshot imutável do estado de um veículo na pista (Padrão Immutable Snapshot do SRS).
 *
 * <p>Permite que o otimizador de estratégia e a interface Swing leiam o estado da
 * corrida sem contenção ou mutação concorrente.</p>
 */
public record CarStateSnapshot(
        int carNumber,
        String driverCode,
        String driverName,
        String teamName,
        String teamColorHex,
        int position,
        int completedLaps,
        long totalTimeMillis,
        long lastLapTimeMillis,
        long gapToLeaderMillis,
        long intervalAheadMillis,
        TireCompound currentCompound,
        int tireAgeLaps,
        Set<TireCompound> usedDryCompounds,
        double fuelRemainingKg,
        double initialFuelKg,
        double projectedFinishFuelKg,
        long basePaceOffsetMillis,
        int pitStopsCompleted,
        TireCompound queuedPitCompound,
        boolean inDirtyAir,
        boolean drsActive,
        boolean atTireCliff,
        boolean fuelReserveWarning,
        List<PitStopRecord> pitHistory
) {
    public CarStateSnapshot {
        Objects.requireNonNull(driverCode, "driverCode é obrigatório");
        Objects.requireNonNull(driverName, "driverName é obrigatório");
        Objects.requireNonNull(teamName, "teamName é obrigatório");
        Objects.requireNonNull(teamColorHex, "teamColorHex é obrigatório");
        Objects.requireNonNull(currentCompound, "currentCompound é obrigatório");
        EnumSet<TireCompound> copyCompounds = EnumSet.noneOf(TireCompound.class);
        if (usedDryCompounds != null) {
            copyCompounds.addAll(usedDryCompounds);
        }
        copyCompounds.add(currentCompound);
        usedDryCompounds = Collections.unmodifiableSet(copyCompounds);
        pitHistory = pitHistory == null ? List.of() : List.copyOf(pitHistory);
    }

    /** Verifica conformidade com a regra FIA BR-SPT-01 (pelo menos 2 compostos secos distintos). */
    public boolean hasFulfilledDryCompoundRule() {
        return usedDryCompounds.size() >= 2;
    }

    public boolean hasQueuedPitStop() {
        return queuedPitCompound != null;
    }
}
