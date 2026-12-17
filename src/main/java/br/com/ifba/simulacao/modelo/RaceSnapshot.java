package br.com.ifba.simulacao.modelo;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import java.util.List;
import java.util.Objects;

/**
 * Snapshot imutável completo de um instante da corrida para renderização no pit-wall.
 */
public record RaceSnapshot(
        CircuitProfile circuit,
        String scenarioId,
        String scenarioName,
        int completedLaps,
        int totalLaps,
        FlagStatus flagStatus,
        int neutralizationLapsRemaining,
        long activePitLossMillis,
        long pitSavingVsGreenMillis,
        long customServiceMillis,
        double activeWearMultiplier,
        boolean cleanAirReferenceMode,
        boolean finished,
        int targetCarNumber,
        int rivalCarNumber,
        List<CarStateSnapshot> cars,
        StrategyRecommendation recommendation,
        List<RaceEvent> eventFeed,
        long tickSequence
) {
    public RaceSnapshot {
        Objects.requireNonNull(circuit, "circuit é obrigatório");
        Objects.requireNonNull(scenarioId, "scenarioId é obrigatório");
        Objects.requireNonNull(scenarioName, "scenarioName é obrigatório");
        Objects.requireNonNull(flagStatus, "flagStatus é obrigatório");
        Objects.requireNonNull(recommendation, "recommendation é obrigatório");
        cars = cars == null ? List.of() : List.copyOf(cars);
        eventFeed = eventFeed == null ? List.of() : List.copyOf(eventFeed);
    }

    public int currentLapNumber() {
        return Math.min(totalLaps, completedLaps + 1);
    }

    public int remainingLaps() {
        return Math.max(0, totalLaps - completedLaps);
    }

    public CarStateSnapshot targetCar() {
        return findCar(targetCarNumber);
    }

    public CarStateSnapshot rivalCar() {
        return findCar(rivalCarNumber);
    }

    public CarStateSnapshot findCar(int carNumber) {
        return cars.stream()
                .filter(c -> c.carNumber() == carNumber)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Carro não encontrado no snapshot: #" + carNumber));
    }
}
