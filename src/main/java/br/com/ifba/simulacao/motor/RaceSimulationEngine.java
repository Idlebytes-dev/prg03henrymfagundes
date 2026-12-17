package br.com.ifba.simulacao.motor;

import br.com.ifba.sessao.entity.Session;
import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.sessao.estado.SessionState;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.estrategia.RaceStrategyOptimizer;
import br.com.ifba.simulacao.fisica.FuelPhysicsModel;
import br.com.ifba.simulacao.fisica.PrecisionMillis;
import br.com.ifba.simulacao.fisica.WakePhysicsModel;
import br.com.ifba.simulacao.modelo.CarStateSnapshot;
import br.com.ifba.simulacao.modelo.DriverProfile;
import br.com.ifba.simulacao.modelo.PitStopRecord;
import br.com.ifba.simulacao.modelo.RaceEvent;
import br.com.ifba.simulacao.modelo.RaceEvent.Category;
import br.com.ifba.simulacao.modelo.RaceEvent.Severity;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.modelo.StrategyRecommendation;
import br.com.ifba.simulacao.motor.SimulationConfig.GridLayoutProfile;
import br.com.ifba.simulacao.pneu.TireCompound;
import br.com.ifba.simulacao.pneu.TireDegradationStrategy;
import br.com.ifba.simulacao.pneu.TireStrategyFactory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

/**
 * Motor determinístico de simulação de corrida seca de 20 carros.
 *
 * <p>100% Java puro, independente de Swing, Spring e JPA. Reutiliza {@link Session}
 * e {@link SessionState} (padrão State) junto com {@link TireDegradationStrategy}
 * (padrão Strategy) e produz snapshots imutáveis ({@link RaceSnapshot}) a cada
 * atualização, mudança de bandeira, confirmação de box ou avanço de volta.</p>
 */
@Slf4j
public final class RaceSimulationEngine {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final int MAX_EVENT_HISTORY = 120;

    private final SimulationConfig initialConfig;
    private final RaceStrategyOptimizer optimizer;

    private Session session;
    private int completedLaps;
    private int neutralizationLapsRemaining;
    private int targetCarNumber;
    private int rivalCarNumber;
    private long tickSequence;
    private final List<MutableCar> cars = new ArrayList<>(20);
    private final Deque<RaceEvent> events = new ArrayDeque<>(MAX_EVENT_HISTORY);
    private RaceSnapshot latestSnapshot;

    public RaceSimulationEngine(SimulationConfig config) {
        this(config, new RaceStrategyOptimizer());
    }

    public RaceSimulationEngine(SimulationConfig config, RaceStrategyOptimizer optimizer) {
        SimulationValidator.requireValid(config);
        this.initialConfig = config;
        this.optimizer = Objects.requireNonNull(optimizer, "optimizer é obrigatório");
        reset();
    }

    public SimulationConfig getInitialConfig() {
        return initialConfig;
    }

    /**
     * Reinicia a simulação para o estado inicial exato, garantindo reprodutibilidade
     * determinística bit-a-bit em qualquer velocidade de playback.
     */
    public synchronized RaceSnapshot reset() {
        CircuitProfile circuit = initialConfig.circuit();
        this.session = new Session(circuit, initialConfig.initialFlag(), initialConfig.customServiceMillis());
        this.completedLaps = initialConfig.completedLaps();
        this.neutralizationLapsRemaining = initialConfig.initialFlag().equals(FlagStatus.SC)
                || initialConfig.initialFlag().equals(FlagStatus.VSC)
                ? initialConfig.initialNeutralizationLaps()
                : 0;
        this.targetCarNumber = initialConfig.targetCarNumber();
        this.rivalCarNumber = initialConfig.rivalCarNumber();
        this.tickSequence = 0L;
        this.events.clear();
        buildInitialGrid();

        addEvent(Category.FLAG, Severity.INFO,
                "Sessão inicializada — " + circuit.displayNameWithSeason(),
                String.format(PT_BR, "Cenário \"%s\" na Volta %d/%d sob %s (perda de pit: %s).",
                        initialConfig.scenarioName(),
                        Math.min(circuit.totalLaps(), completedLaps + 1),
                        circuit.totalLaps(),
                        session.getFlagStatus().getNomePtBr(),
                        PrecisionMillis.formatExactSeconds3(session.getPitLaneLossMillis())));

        this.latestSnapshot = buildSnapshot();
        return this.latestSnapshot;
    }

    public synchronized RaceSnapshot getSnapshot() {
        return latestSnapshot;
    }

    /**
     * Altera imediatamente o estado da bandeira sem avançar voltas e recalcula
     * toda a matriz estratégica sobre o snapshot atual.
     */
    public synchronized RaceSnapshot changeFlag(FlagStatus newFlag, int neutralizationLaps) {
        Objects.requireNonNull(newFlag, "newFlag é obrigatório");
        if (completedLaps >= initialConfig.circuit().totalLaps()) {
            return latestSnapshot;
        }
        FlagStatus previous = session.getFlagStatus();
        session.transitionTo(newFlag);
        if (newFlag == FlagStatus.SC || newFlag == FlagStatus.VSC) {
            this.neutralizationLapsRemaining = Math.max(0, neutralizationLaps);
        } else {
            this.neutralizationLapsRemaining = 0;
        }
        this.tickSequence++;

        if (previous != newFlag) {
            Severity sev = switch (newFlag) {
                case GREEN -> Severity.POSITIVE;
                case VSC, SC -> Severity.WARNING;
                case RED -> Severity.CRITICAL;
            };
            String detail = newFlag == FlagStatus.RED
                    ? "Corrida suspensa. Progressão de voltas interrompida até a relargada."
                    : String.format(PT_BR,
                            "Perda no pit lane atualizada para %s (economia vs Verde: %s).",
                            PrecisionMillis.formatExactSeconds3(session.getPitLaneLossMillis()),
                            PrecisionMillis.formatExactSeconds3(
                                    initialConfig.circuit().savingVsGreenMillis(newFlag, initialConfig.customServiceMillis())));
            addEvent(Category.FLAG, sev, "Bandeira alterada: " + newFlag.getNomePtBr(), detail);
            log.info("Transição de bandeira na volta {}: {} -> {} (perda pit={} ms)",
                    completedLaps + 1, previous, newFlag, session.getPitLaneLossMillis());
        }

        this.latestSnapshot = buildSnapshot();
        return this.latestSnapshot;
    }

    public synchronized RaceSnapshot changeFlag(FlagStatus newFlag) {
        // No modo de referência em ar limpo, SC/VSC representa a janela imediata antes da relargada (0 voltas extras neutralizadas)
        int defaultNeutralLaps = initialConfig.cleanAirReferenceMode()
                ? 0
                : (newFlag == FlagStatus.SC ? 2 : (newFlag == FlagStatus.VSC ? 1 : 0));
        return changeFlag(newFlag, defaultNeutralLaps);
    }

    /**
     * Agenda um pit stop para a próxima volta (pode ser cancelado antes do avanço da volta).
     */
    public synchronized RaceSnapshot queuePitStop(int carNumber, TireCompound compound) {
        Objects.requireNonNull(compound, "composto é obrigatório");
        if (completedLaps >= initialConfig.circuit().totalLaps()) {
            return latestSnapshot;
        }
        MutableCar car = requireCar(carNumber);
        car.queuedPitCompound = compound;
        this.tickSequence++;

        addEvent(Category.PIT, Severity.INFO,
                "Box confirmado para #" + car.profile.carNumber() + " " + car.profile.code(),
                "Parada agendada na entrada da Volta " + (completedLaps + 1)
                        + " para montar composto " + compound.getNomePtBr()
                        + " (pode ser cancelada antes da volta avançar).");

        this.latestSnapshot = buildSnapshot();
        return this.latestSnapshot;
    }

    /**
     * Cancela um pit stop previamente agendado antes do comprometimento da volta.
     */
    public synchronized RaceSnapshot cancelQueuedPitStop(int carNumber) {
        MutableCar car = requireCar(carNumber);
        if (car.queuedPitCompound != null) {
            TireCompound cancelled = car.queuedPitCompound;
            car.queuedPitCompound = null;
            this.tickSequence++;
            addEvent(Category.PIT, Severity.WARNING,
                    "Box cancelado — #" + car.profile.carNumber() + " " + car.profile.code(),
                    "Chamada para composto " + cancelled.getNomePtBr() + " abortada antes da entrada nos boxes.");
            this.latestSnapshot = buildSnapshot();
        }
        return this.latestSnapshot;
    }

    public synchronized RaceSnapshot selectTargetCar(int carNumber) {
        requireCar(carNumber);
        if (carNumber == rivalCarNumber) {
            // Troca automática do rival para evitar duplicidade
            int fallback = cars.stream()
                    .map(c -> c.profile.carNumber())
                    .filter(num -> num != carNumber)
                    .findFirst()
                    .orElse(rivalCarNumber);
            this.rivalCarNumber = fallback;
        }
        this.targetCarNumber = carNumber;
        this.tickSequence++;
        this.latestSnapshot = buildSnapshot();
        return this.latestSnapshot;
    }

    public synchronized RaceSnapshot selectRivalCar(int carNumber) {
        requireCar(carNumber);
        if (carNumber != targetCarNumber) {
            this.rivalCarNumber = carNumber;
            this.tickSequence++;
            this.latestSnapshot = buildSnapshot();
        }
        return this.latestSnapshot;
    }

    /**
     * Avança exatamente uma volta determinística para todos os 20 carros.
     * Sob Bandeira Vermelha ou após a volta final, mantém o estado congelado.
     */
    public synchronized RaceSnapshot stepLap() {
        CircuitProfile circuit = initialConfig.circuit();
        if (completedLaps >= circuit.totalLaps()) {
            return latestSnapshot;
        }

        SessionState currentState = session.getCurrentState();
        if (!currentState.isRaceProgressing()) {
            addEvent(Category.FLAG, Severity.WARNING,
                    "Progressão suspensa (Bandeira Vermelha)",
                    "Voltas não avançam sob Bandeira Vermelha. Altere para Bandeira Verde para relargar.");
            this.tickSequence++;
            this.latestSnapshot = buildSnapshot();
            return this.latestSnapshot;
        }

        int lapNumber = completedLaps + 1;
        FlagStatus flagAtLapStart = currentState.getFlagStatus();
        long pitLossActiveMillis = session.getPitLaneLossMillis();
        boolean neutralizedTrackLap = currentState.isNeutralized() && neutralizationLapsRemaining > 0;
        SessionState trackLapState = neutralizedTrackLap
                ? currentState
                : circuit.createSessionState(FlagStatus.GREEN, initialConfig.customServiceMillis());

        // Ordenar carros por posição atual (tempo acumulado crescente)
        cars.sort(Comparator.comparingLong((MutableCar c) -> c.totalTimeMillis)
                .thenComparingInt(c -> c.profile.carNumber()));

        int[] prevPositions = new int[cars.size()];
        for (int i = 0; i < cars.size(); i++) {
            prevPositions[i] = i + 1;
        }

        // Decisões de pit da IA para os outros 19 carros (determinístico)
        for (int i = 0; i < cars.size(); i++) {
            MutableCar car = cars.get(i);
            if (car.profile.carNumber() != targetCarNumber && car.queuedPitCompound == null) {
                TireCompound aiDecision = decideAiPitStop(car, lapNumber, circuit, flagAtLapStart);
                if (aiDecision != null) {
                    car.queuedPitCompound = aiDecision;
                }
            }
        }

        double effectiveWear = initialConfig.effectiveWearMultiplier();
        double baseBurnKg = circuit.baseFuelBurnPerLapKg();
        long[] prevCarTimes = new long[cars.size()];
        for (int i = 0; i < cars.size(); i++) {
            prevCarTimes[i] = cars.get(i).totalTimeMillis;
        }

        // Simular a volta para cada carro preservando identidade e debitando pit uma única vez
        List<PendingPitLog> pitsThisLap = new ArrayList<>();
        for (int i = 0; i < cars.size(); i++) {
            MutableCar car = cars.get(i);
            int posBefore = prevPositions[i];
            boolean pitted = false;
            long pitCostMillis = 0L;
            TireCompound oldCompound = car.currentCompound;

            if (car.queuedPitCompound != null) {
                TireCompound nextComp = car.queuedPitCompound;
                car.queuedPitCompound = null;
                car.currentCompound = nextComp;
                car.usedDryCompounds.add(nextComp);
                car.tireAgeLaps = 0;
                car.pitStopsCompleted++;
                pitCostMillis = pitLossActiveMillis;
                pitted = true;
                pitsThisLap.add(new PendingPitLog(car, oldCompound, nextComp, flagAtLapStart, pitCostMillis, posBefore));
            }

            TireDegradationStrategy strat = TireStrategyFactory.forCompound(car.currentCompound);
            long gapAheadBefore = (i == 0) ? Long.MAX_VALUE : Math.max(0L, prevCarTimes[i] - prevCarTimes[i - 1]);

            boolean applyTraffic = !initialConfig.cleanAirReferenceMode() && !neutralizedTrackLap && !pitted;
            boolean dirtyAir = applyTraffic && WakePhysicsModel.isInDirtyAir(gapAheadBefore);
            boolean drsActive = applyTraffic
                    && WakePhysicsModel.isDrsEligible(gapAheadBefore, trackLapState.isDrsAllowed(), completedLaps);

            double wakeWearMult = dirtyAir ? WakePhysicsModel.calculateThermalWearMultiplier(gapAheadBefore) : 1.0;
            double fuelDeltaSec = FuelPhysicsModel.calculateMassDeltaSeconds(
                    car.initialFuelKg, car.fuelRemainingKg, circuit.fuelEffectMillisPerKg());
            double baseLapSec = (circuit.baseLapTimeMillis() + car.profile.basePaceOffsetMillis()) / 1000.0;

            double trackLapSec;
            if (neutralizedTrackLap) {
                double tireDeltaSec = strat.calculateLapDeltaSeconds(
                        car.tireAgeLaps, effectiveWear * trackLapState.getTireWearMultiplier(), pitted);
                trackLapSec = (baseLapSec + fuelDeltaSec) * trackLapState.getLapPaceMultiplier() + tireDeltaSec * 0.25;
            } else {
                double tireDeltaSec = strat.calculateLapDeltaSeconds(
                        car.tireAgeLaps, effectiveWear * wakeWearMult, pitted);
                double cleanLapSec = baseLapSec + fuelDeltaSec + tireDeltaSec;
                double trafficDeltaSec = 0.0;

                if (dirtyAir && i > 0) {
                    double aeroLoss = WakePhysicsModel.calculateAeroLossSeconds(
                            gapAheadBefore, circuit.dirtyAirPenaltyMillis());
                    double drsGain = WakePhysicsModel.calculateDrsGainSeconds(
                            gapAheadBefore, trackLapState.isDrsAllowed(), completedLaps, circuit.drsGainMillis());
                    MutableCar aheadCar = cars.get(i - 1);
                    double aheadLapSec = aheadCar.lastLapTimeMillis > 0L
                            ? aheadCar.lastLapTimeMillis / 1000.0
                            : baseLapSec;
                    double paceAdvantage = aheadLapSec - cleanLapSec;
                    double requiredPassDelta = circuit.overtakingDeltaMillis() / 1000.0;

                    if (paceAdvantage > 0.0 && (paceAdvantage + drsGain) < requiredPassDelta) {
                        // Bloqueado pelo carro da frente
                        double targetTimeToStayBehind = (aheadCar.totalTimeMillis + 550L) / 1000.0;
                        double minBlockedLap = targetTimeToStayBehind - (car.totalTimeMillis / 1000.0);
                        trafficDeltaSec = Math.max(aeroLoss, minBlockedLap - cleanLapSec);
                    } else {
                        trafficDeltaSec = aeroLoss - drsGain;
                    }
                }
                trackLapSec = cleanLapSec + trafficDeltaSec;
            }

            long trackLapMillis = PrecisionMillis.secondsToMillisHalfUp(trackLapSec);
            long totalLapMillis = trackLapMillis + pitCostMillis;

            car.totalTimeMillis += totalLapMillis;
            car.lastLapTimeMillis = totalLapMillis;
            car.completedLaps = lapNumber;
            car.tireAgeLaps++;
            car.fuelRemainingKg = Math.max(0.0,
                    car.fuelRemainingKg - FuelPhysicsModel.calculateLapBurnKg(baseBurnKg, trackLapState));
            car.inDirtyAir = dirtyAir;
            car.drsActive = drsActive;
            car.atTireCliff = strat.isAtOrPastCliff(car.tireAgeLaps);
        }

        // Compressão de pelotão realista sob Safety Car ativo
        if (flagAtLapStart == FlagStatus.SC && neutralizedTrackLap) {
            cars.sort(Comparator.comparingLong((MutableCar c) -> c.totalTimeMillis));
            long leaderTime = cars.getFirst().totalTimeMillis;
            for (int i = 1; i < cars.size(); i++) {
                MutableCar car = cars.get(i);
                long maxAllowedBehind = leaderTime + (i * 1_100L);
                if (car.totalTimeMillis > maxAllowedBehind) {
                    car.totalTimeMillis = (car.totalTimeMillis + maxAllowedBehind) / 2L;
                }
            }
        }

        // Reordenar classificação final da volta
        cars.sort(Comparator.comparingLong((MutableCar c) -> c.totalTimeMillis)
                .thenComparingInt(c -> c.profile.carNumber()));

        this.completedLaps = lapNumber;

        // Registrar pit stops concluídos com posição antes e depois
        for (PendingPitLog log : pitsThisLap) {
            int posAfter = positionOf(log.car.profile.carNumber());
            log.car.pitHistory.add(new PitStopRecord(
                    lapNumber, log.fromCompound, log.toCompound, log.flag,
                    log.pitLossMillis, log.posBefore, posAfter));
            if (log.car.profile.carNumber() == targetCarNumber || log.car.profile.carNumber() == rivalCarNumber) {
                addEvent(Category.PIT, Severity.POSITIVE,
                        String.format(PT_BR, "Pit stop concluído — #%d %s (P%d → P%d)",
                                log.car.profile.carNumber(), log.car.profile.code(), log.posBefore, posAfter),
                        String.format(PT_BR, "Troca %s → %s sob %s (perda debitada: %s).",
                                log.fromCompound.getNomePtBr(), log.toCompound.getNomePtBr(),
                                log.flag.getNomePtBr(), PrecisionMillis.formatExactSeconds3(log.pitLossMillis)));
            }
        }

        // Emitir alertas relevantes do piloto alvo após a volta
        MutableCar target = requireCar(targetCarNumber);
        if (target.atTireCliff) {
            addEvent(Category.TIRE, Severity.CRITICAL,
                    "Cliff térmico atingido — " + target.profile.code(),
                    String.format(PT_BR, "Composto %s atingiu %d voltas. Queda acentuada de ritmo em andamento.",
                            target.currentCompound.getNomePtBr(), target.tireAgeLaps));
        }

        // Gerenciar término automático da neutralização (SC / VSC)
        if (currentState.isNeutralized() && currentState.isRaceProgressing()) {
            if (neutralizationLapsRemaining <= 1) {
                neutralizationLapsRemaining = 0;
                session.transitionTo(FlagStatus.GREEN);
                addEvent(Category.FLAG, Severity.POSITIVE,
                        "Relargada — Bandeira Verde",
                        "Período de " + flagAtLapStart.getNomePtBr() + " encerrado. "
                                + "Perda de pit restaurada para "
                                + PrecisionMillis.formatExactSeconds3(session.getPitLaneLossMillis()) + ".");
            } else {
                neutralizationLapsRemaining--;
            }
        }

        // Chegada da corrida
        if (completedLaps >= circuit.totalLaps()) {
            MutableCar winner = cars.getFirst();
            addEvent(Category.FINISH, Severity.POSITIVE,
                    "Bandeira quadriculada! Vitória de " + winner.profile.fullName(),
                    String.format(PT_BR, "%s (#%d) venceu em %s. Piloto alvo %s concluiu em P%d.",
                            winner.profile.fullName(), winner.profile.carNumber(),
                            circuit.displayNameWithSeason(), target.profile.code(),
                            positionOf(targetCarNumber)));
        }

        this.tickSequence++;
        this.latestSnapshot = buildSnapshot();
        return this.latestSnapshot;
    }

    private TireCompound decideAiPitStop(
            MutableCar car, int nextLap, CircuitProfile circuit, FlagStatus flag) {
        // Em modo de referência em ar limpo, rivais mantêm trajetória estável para isolar a comparação matemática
        if (initialConfig.cleanAirReferenceMode()) {
            return null;
        }
        int remainingLaps = circuit.totalLaps() - completedLaps;
        if (remainingLaps <= 2) {
            return null;
        }
        TireDegradationStrategy strat = TireStrategyFactory.forCompound(car.currentCompound);
        boolean mustFulfillRule = car.usedDryCompounds.size() < 2;
        boolean pastCliff = strat.isAtOrPastCliff(car.tireAgeLaps);
        boolean scOpportunity = (flag == FlagStatus.SC || flag == FlagStatus.VSC)
                && car.tireAgeLaps >= Math.max(10, strat.getCliffLap() - 6)
                && remainingLaps >= 6;
        boolean nearEndMustPit = mustFulfillRule && remainingLaps <= 8;

        if (!pastCliff && !scOpportunity && !nearEndMustPit) {
            return null;
        }
        // Escolher composto legal adequado às voltas restantes
        List<TireCompound> preference = remainingLaps <= 14
                ? List.of(TireCompound.SOFT, TireCompound.MEDIUM, TireCompound.HARD)
                : (remainingLaps <= 26
                        ? List.of(TireCompound.MEDIUM, TireCompound.HARD, TireCompound.SOFT)
                        : List.of(TireCompound.HARD, TireCompound.MEDIUM, TireCompound.SOFT));
        for (TireCompound c : preference) {
            if (!mustFulfillRule || !car.usedDryCompounds.contains(c)) {
                return c;
            }
        }
        return TireCompound.MEDIUM;
    }

    private void buildInitialGrid() {
        cars.clear();
        CircuitProfile circuit = initialConfig.circuit();
        List<DriverProfile> roster = DriverProfile.defaultGrid();
        long baseRaceTimeSoFar = completedLaps * circuit.baseLapTimeMillis();
        int remainingLaps = initialConfig.remainingLaps();
        double defaultRemainingFuel = Math.max(2.5, (remainingLaps * circuit.baseFuelBurnPerLapKg()) + 2.2);
        double defaultInitialFuel = defaultRemainingFuel + (completedLaps * circuit.baseFuelBurnPerLapKg());

        // Ordenar pelotão posicionando Target e Rival conforme o layout escolhido
        List<DriverProfile> ordered = arrangeOrder(roster);
        long[] gapsFromLeader = computeInitialGapsFromLeader(ordered.size(), circuit);

        int targetIdx = indexOfDriver(ordered, targetCarNumber);
        int rivalIdx = indexOfDriver(ordered, rivalCarNumber);

        for (int i = 0; i < ordered.size(); i++) {
            DriverProfile driver = ordered.get(i);
            boolean isTarget = (i == targetIdx);
            boolean isRival = (i == rivalIdx);

            TireCompound compound;
            int age;
            EnumSet<TireCompound> used = EnumSet.noneOf(TireCompound.class);
            double fuelRemaining;
            double initialFuel;
            int stops;

            if (isTarget) {
                compound = initialConfig.targetCompound();
                age = initialConfig.targetTireAgeLaps();
                used.addAll(initialConfig.targetPriorCompounds());
                used.add(compound);
                fuelRemaining = initialConfig.targetFuelKg();
                initialFuel = fuelRemaining + (completedLaps * circuit.baseFuelBurnPerLapKg());
                stops = initialConfig.targetPriorCompounds().isEmpty() ? 0 : initialConfig.targetPriorCompounds().size();
            } else if (isRival && initialConfig.gridLayoutProfile() == GridLayoutProfile.UNDERCUT_BATTLE) {
                compound = TireCompound.MEDIUM;
                age = Math.min(completedLaps, initialConfig.targetTireAgeLaps() + 1);
                used.add(TireCompound.SOFT);
                used.add(compound);
                fuelRemaining = defaultRemainingFuel;
                initialFuel = defaultInitialFuel;
                stops = 1;
            } else {
                compound = assignDeterministicCompound(i, completedLaps);
                age = assignDeterministicTireAge(i, completedLaps, compound);
                used.add(compound);
                if (completedLaps >= 18) {
                    used.add(compound == TireCompound.HARD ? TireCompound.MEDIUM : TireCompound.HARD);
                }
                fuelRemaining = defaultRemainingFuel + ((i % 4) * 0.25);
                initialFuel = fuelRemaining + (completedLaps * circuit.baseFuelBurnPerLapKg());
                stops = used.size() - 1;
            }

            long totalTime = baseRaceTimeSoFar + gapsFromLeader[i];
            long prevLapEst = completedLaps > 0
                    ? circuit.baseLapTimeMillis() + driver.basePaceOffsetMillis()
                    : 0L;

            MutableCar car = new MutableCar(
                    driver, completedLaps, totalTime, prevLapEst,
                    compound, age, used, fuelRemaining, initialFuel, stops);
            car.atTireCliff = TireStrategyFactory.forCompound(compound).isAtOrPastCliff(age);
            cars.add(car);
        }

        cars.sort(Comparator.comparingLong((MutableCar c) -> c.totalTimeMillis)
                .thenComparingInt(c -> c.profile.carNumber()));
    }

    private List<DriverProfile> arrangeOrder(List<DriverProfile> roster) {
        List<DriverProfile> others = new ArrayList<>();
        DriverProfile target = null;
        DriverProfile rival = null;
        for (DriverProfile d : roster) {
            if (d.carNumber() == targetCarNumber) {
                target = d;
            } else if (d.carNumber() == rivalCarNumber) {
                rival = d;
            } else {
                others.add(d);
            }
        }
        int desiredTargetSlot = switch (initialConfig.gridLayoutProfile()) {
            case CLEAN_AIR_REFERENCE, UNDERCUT_BATTLE, TRAFFIC_TRAIN_BEHIND -> 2; // P3
            case LATE_STINT_PRESSURE -> 3; // P4
            case STANDARD_RACE -> 2;
        };
        int desiredRivalSlot = initialConfig.rivalGapToTargetMillis() >= 0L
                ? Math.max(0, desiredTargetSlot - 1) // Rival imediatamente à frente
                : Math.min(roster.size() - 1, desiredTargetSlot + 1); // Rival atrás

        DriverProfile[] slots = new DriverProfile[roster.size()];
        slots[desiredTargetSlot] = target;
        slots[desiredRivalSlot] = rival;
        int cursor = 0;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == null) {
                slots[i] = others.get(cursor++);
            }
        }
        return List.of(slots);
    }

    private long[] computeInitialGapsFromLeader(int size, CircuitProfile circuit) {
        long[] gaps = new long[size];
        GridLayoutProfile layout = initialConfig.gridLayoutProfile();

        if (layout == GridLayoutProfile.TRAFFIC_TRAIN_BEHIND) {
            // P1..P3 espaçados em ar limpo; trem denso de carros lentos exatamente a ~pitLoss atrás de P3!
            long pitLoss = circuit.greenPitLossMillis();
            gaps[0] = 0L;
            gaps[1] = 2_800L;
            gaps[2] = gaps[1] + Math.max(2_500L, initialConfig.targetGapToAheadMillis());
            gaps[3] = gaps[2] + 4_500L;
            gaps[4] = gaps[3] + 5_000L;
            gaps[5] = gaps[4] + 5_500L;
            // Posicionar trem de tráfego logo à frente do ponto de retorno do pit stop de P3
            long trainStart = gaps[2] + pitLoss - 480L;
            for (int i = 6; i < size; i++) {
                gaps[i] = trainStart + ((i - 6) * 650L);
            }
            return gaps;
        }

        if (layout == GridLayoutProfile.UNDERCUT_BATTLE) {
            gaps[0] = 0L;
            gaps[1] = 4_800L; // Rival P2
            gaps[2] = gaps[1] + Math.max(500L, initialConfig.targetGapToAheadMillis()); // Target P3 colado
            gaps[3] = gaps[2] + 4_200L;
            // Criar grande janela de ar limpo no ponto de retorno do pit stop
            long pitLoss = circuit.greenPitLossMillis();
            gaps[4] = gaps[2] + pitLoss - 5_200L;
            gaps[5] = gaps[2] + pitLoss + 4_800L;
            for (int i = 6; i < size; i++) {
                gaps[i] = gaps[i - 1] + 2_200L;
            }
            return gaps;
        }

        // Padrão limpo e equilibrado (CLEAN_AIR_REFERENCE, STANDARD_RACE, LATE_STINT_PRESSURE)
        gaps[0] = 0L;
        for (int i = 1; i < size; i++) {
            long spacing;
            if (layout == GridLayoutProfile.CLEAN_AIR_REFERENCE) {
                spacing = (i == 2) ? Math.max(3_000L, initialConfig.targetGapToAheadMillis()) : 4_200L;
            } else if (i == 2) {
                spacing = Math.max(800L, initialConfig.targetGapToAheadMillis());
            } else {
                spacing = 1_800L + ((i % 3) * 650L);
            }
            gaps[i] = gaps[i - 1] + spacing;
        }
        return gaps;
    }

    private TireCompound assignDeterministicCompound(int gridIdx, int lapsDone) {
        if (lapsDone < 10) {
            return switch (gridIdx % 3) {
                case 0 -> TireCompound.MEDIUM;
                case 1 -> TireCompound.SOFT;
                default -> TireCompound.HARD;
            };
        }
        return switch (gridIdx % 3) {
            case 0 -> TireCompound.HARD;
            case 1 -> TireCompound.MEDIUM;
            default -> TireCompound.HARD;
        };
    }

    private int assignDeterministicTireAge(int gridIdx, int lapsDone, TireCompound compound) {
        if (lapsDone == 0) {
            return 0;
        }
        int maxAge = Math.min(lapsDone, Math.max(6, TireStrategyFactory.forCompound(compound).getCliffLap() - 6));
        return Math.min(maxAge, 6 + (gridIdx % 10));
    }

    private int indexOfDriver(List<DriverProfile> ordered, int carNumber) {
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).carNumber() == carNumber) {
                return i;
            }
        }
        throw new IllegalStateException("Carro não localizado na ordenação: #" + carNumber);
    }

    private MutableCar requireCar(int carNumber) {
        return cars.stream()
                .filter(c -> c.profile.carNumber() == carNumber)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Carro não encontrado: #" + carNumber));
    }

    private int positionOf(int carNumber) {
        for (int i = 0; i < cars.size(); i++) {
            if (cars.get(i).profile.carNumber() == carNumber) {
                return i + 1;
            }
        }
        return cars.size();
    }

    private RaceSnapshot buildSnapshot() {
        CircuitProfile circuit = initialConfig.circuit();
        SessionState currentState = session.getCurrentState();
        int remainingLaps = Math.max(0, circuit.totalLaps() - completedLaps);

        List<CarStateSnapshot> carSnapshots = new ArrayList<>(cars.size());
        long leaderTime = cars.isEmpty() ? 0L : cars.getFirst().totalTimeMillis;
        long prevTime = leaderTime;

        for (int i = 0; i < cars.size(); i++) {
            MutableCar car = cars.get(i);
            long gapLeader = i == 0 ? 0L : Math.max(0L, car.totalTimeMillis - leaderTime);
            long intervalAhead = i == 0 ? 0L : Math.max(0L, car.totalTimeMillis - prevTime);
            prevTime = car.totalTimeMillis;

            double projectedFinishFuel = FuelPhysicsModel.projectFinishFuelKg(
                    car.fuelRemainingKg, remainingLaps, circuit.baseFuelBurnPerLapKg(),
                    neutralizationLapsRemaining, currentState);
            boolean fuelWarn = FuelPhysicsModel.isParcFermeReserveEndangered(projectedFinishFuel);

            carSnapshots.add(new CarStateSnapshot(
                    car.profile.carNumber(),
                    car.profile.code(),
                    car.profile.fullName(),
                    car.profile.teamName(),
                    car.profile.teamColorHex(),
                    i + 1,
                    car.completedLaps,
                    car.totalTimeMillis,
                    car.lastLapTimeMillis,
                    gapLeader,
                    intervalAhead,
                    car.currentCompound,
                    car.tireAgeLaps,
                    car.usedDryCompounds,
                    car.fuelRemainingKg,
                    car.initialFuelKg,
                    projectedFinishFuel,
                    car.profile.basePaceOffsetMillis(),
                    car.pitStopsCompleted,
                    car.queuedPitCompound,
                    car.inDirtyAir,
                    car.drsActive,
                    car.atTireCliff,
                    fuelWarn,
                    car.pitHistory
            ));
        }

        CarStateSnapshot targetSnap = carSnapshots.stream()
                .filter(c -> c.carNumber() == targetCarNumber)
                .findFirst()
                .orElseThrow();
        CarStateSnapshot rivalSnap = carSnapshots.stream()
                .filter(c -> c.carNumber() == rivalCarNumber)
                .findFirst()
                .orElse(null);

        StrategyRecommendation recommendation = optimizer.optimize(
                circuit,
                currentState,
                completedLaps,
                neutralizationLapsRemaining,
                initialConfig.customServiceMillis(),
                initialConfig.effectiveWearMultiplier(),
                initialConfig.cleanAirReferenceMode(),
                carSnapshots,
                targetSnap,
                rivalSnap
        );

        long savingVsGreen = circuit.savingVsGreenMillis(
                currentState.getFlagStatus(), initialConfig.customServiceMillis());

        return new RaceSnapshot(
                circuit,
                initialConfig.scenarioId(),
                initialConfig.scenarioName(),
                completedLaps,
                circuit.totalLaps(),
                currentState.getFlagStatus(),
                neutralizationLapsRemaining,
                session.getPitLaneLossMillis(),
                savingVsGreen,
                initialConfig.customServiceMillis(),
                initialConfig.effectiveWearMultiplier(),
                initialConfig.cleanAirReferenceMode(),
                completedLaps >= circuit.totalLaps(),
                targetCarNumber,
                rivalCarNumber,
                carSnapshots,
                recommendation,
                new ArrayList<>(events),
                tickSequence
        );
    }

    private void addEvent(Category category, Severity severity, String title, String detail) {
        int lap = Math.min(initialConfig.circuit().totalLaps(), completedLaps + (completedLaps == 0 ? 1 : 0));
        events.addFirst(new RaceEvent(lap, category, severity, title, detail));
        while (events.size() > MAX_EVENT_HISTORY) {
            events.removeLast();
        }
    }

    private record PendingPitLog(
            MutableCar car,
            TireCompound fromCompound,
            TireCompound toCompound,
            FlagStatus flag,
            long pitLossMillis,
            int posBefore
    ) {
    }

    private static final class MutableCar {
        final DriverProfile profile;
        int completedLaps;
        long totalTimeMillis;
        long lastLapTimeMillis;
        TireCompound currentCompound;
        int tireAgeLaps;
        final Set<TireCompound> usedDryCompounds;
        double fuelRemainingKg;
        final double initialFuelKg;
        int pitStopsCompleted;
        TireCompound queuedPitCompound;
        boolean inDirtyAir;
        boolean drsActive;
        boolean atTireCliff;
        final List<PitStopRecord> pitHistory = new ArrayList<>();

        MutableCar(
                DriverProfile profile,
                int completedLaps,
                long totalTimeMillis,
                long lastLapTimeMillis,
                TireCompound currentCompound,
                int tireAgeLaps,
                Set<TireCompound> usedDryCompounds,
                double fuelRemainingKg,
                double initialFuelKg,
                int pitStopsCompleted
        ) {
            this.profile = profile;
            this.completedLaps = completedLaps;
            this.totalTimeMillis = totalTimeMillis;
            this.lastLapTimeMillis = lastLapTimeMillis;
            this.currentCompound = currentCompound;
            this.tireAgeLaps = tireAgeLaps;
            this.usedDryCompounds = EnumSet.copyOf(usedDryCompounds);
            this.fuelRemainingKg = fuelRemainingKg;
            this.initialFuelKg = initialFuelKg;
            this.pitStopsCompleted = pitStopsCompleted;
        }
    }
}
