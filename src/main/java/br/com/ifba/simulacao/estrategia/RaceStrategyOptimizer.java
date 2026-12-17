package br.com.ifba.simulacao.estrategia;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.sessao.estado.GreenFlagState;
import br.com.ifba.sessao.estado.SessionState;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.fisica.FuelPhysicsModel;
import br.com.ifba.simulacao.fisica.PrecisionMillis;
import br.com.ifba.simulacao.fisica.WakePhysicsModel;
import br.com.ifba.simulacao.modelo.CarStateSnapshot;
import br.com.ifba.simulacao.modelo.StrategyOption;
import br.com.ifba.simulacao.modelo.StrategyRecommendation;
import br.com.ifba.simulacao.modelo.StrategyRecommendation.CallType;
import br.com.ifba.simulacao.modelo.StrategyRecommendation.RiskLevel;
import br.com.ifba.simulacao.modelo.UndercutOvercutAnalysis;
import br.com.ifba.simulacao.pneu.TireCompound;
import br.com.ifba.simulacao.pneu.TireDegradationStrategy;
import br.com.ifba.simulacao.pneu.TireStrategyFactory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Motor matemático puro de otimização de estratégia de corrida (SRS FR-OPT-01 / FR-OPT-02).
 *
 * <p>Opera exclusivamente sobre snapshots imutáveis ({@link CarStateSnapshot}) sem
 * dependências de Swing, Spring ou persistência. Compara permanecer na pista contra
 * todas as combinações legais de volta de parada e composto seco até a mesma volta final.</p>
 */
public final class RaceStrategyOptimizer {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final long PIT_WINDOW_TOLERANCE_MILLIS = 1_500L;

    public StrategyRecommendation optimize(
            CircuitProfile circuit,
            SessionState currentState,
            int completedLaps,
            int neutralizationLapsRemaining,
            long customServiceMillis,
            double effectiveWearFactor,
            boolean cleanAirReferenceMode,
            List<CarStateSnapshot> allCars,
            CarStateSnapshot targetCar,
            CarStateSnapshot rivalCar
    ) {
        long startNanos = System.nanoTime();
        Objects.requireNonNull(circuit, "circuit é obrigatório");
        Objects.requireNonNull(currentState, "currentState é obrigatório");
        Objects.requireNonNull(allCars, "allCars é obrigatório");
        Objects.requireNonNull(targetCar, "targetCar é obrigatório");

        int totalLaps = circuit.totalLaps();
        int remainingLaps = Math.max(0, totalLaps - completedLaps);

        if (remainingLaps == 0) {
            return buildFinishedRecommendation(targetCar, startNanos);
        }

        FlagStatus activeFlag = currentState.getFlagStatus();
        SessionState greenState = circuit.createSessionState(FlagStatus.GREEN, customServiceMillis);
        SessionState evaluationState = activeFlag == FlagStatus.RED ? greenState : currentState;
        int effectiveNeutralLaps = evaluationState.isNeutralized()
                ? Math.min(remainingLaps, Math.max(0, neutralizationLapsRemaining))
                : 0;

        int nextLap = completedLaps + 1;

        List<CarStateSnapshot> otherCars = allCars.stream()
                .filter(c -> c.carNumber() != targetCar.carNumber())
                .toList();

        RivalProjection rivalProjection = projectRivals(
                circuit, evaluationState, greenState, otherCars,
                remainingLaps, effectiveNeutralLaps, effectiveWearFactor);

        // 1. Avaliar opção "Ficar na pista" (0 paradas adicionais)
        SimulatedLine stayOutLine = simulateStintLine(
                circuit, evaluationState, greenState, targetCar,
                remainingLaps, effectiveNeutralLaps, effectiveWearFactor,
                cleanAirReferenceMode, rivalProjection,
                -1, null, 0L);

        boolean stayOutLegal = targetCar.hasFulfilledDryCompoundRule();
        long stayOutFinishMillis = targetCar.totalTimeMillis()
                + PrecisionMillis.secondsToMillisHalfUp(stayOutLine.totalSeconds);
        long[] zeroCurve = new long[remainingLaps];

        StrategyOption stayOutOption = new StrategyOption(
                "STAY_OUT",
                "Ficar na pista (" + targetCar.currentCompound().getNomePtBr() + ")",
                true,
                0,
                null,
                stayOutLegal,
                stayOutLegal ? null : "Regulamento FIA (BR-SPT-01): exige ao menos 2 compostos secos distintos.",
                stayOutFinishMillis,
                0L,
                0L,
                0L,
                0L,
                PrecisionMillis.secondsToMillisHalfUp(stayOutLine.trafficLossSeconds),
                targetCar.position(),
                null,
                Long.MAX_VALUE,
                false,
                stayOutLine.cliffRisk,
                zeroCurve
        );

        // 2. Avaliar todas as combinações de volta de parada k ∈ [nextLap..totalLaps] e composto C
        List<StrategyOption> allEvaluated = new ArrayList<>(1 + remainingLaps * TireCompound.values().length);
        allEvaluated.add(stayOutOption);

        long immediatePitLossMillis = circuit.effectivePitLossMillis(
                evaluationState.getFlagStatus(), customServiceMillis);
        long greenPitLossMillis = circuit.effectivePitLossMillis(FlagStatus.GREEN, customServiceMillis);

        for (int pitOffset = 0; pitOffset < remainingLaps; pitOffset++) {
            int pitLap = nextLap + pitOffset;
            // Apenas a parada imediata recebe o desconto da bandeira ativa; paradas posteriores pagam Bandeira Verde.
            long pitLossForLapMillis = (pitOffset == 0) ? immediatePitLossMillis : greenPitLossMillis;

            for (TireCompound candidate : TireCompound.values()) {
                Set<TireCompound> resultingCompounds = EnumSet.copyOf(targetCar.usedDryCompounds());
                resultingCompounds.add(candidate);
                boolean legal = resultingCompounds.size() >= 2;

                SimulatedLine line = simulateStintLine(
                        circuit, evaluationState, greenState, targetCar,
                        remainingLaps, effectiveNeutralLaps, effectiveWearFactor,
                        cleanAirReferenceMode, rivalProjection,
                        pitOffset, candidate, pitLossForLapMillis);

                double netGainSeconds = stayOutLine.totalSeconds - line.totalSeconds;
                double tireGainSeconds = stayOutLine.pureTrackSeconds - line.pureTrackSeconds;

                long finishMillis = targetCar.totalTimeMillis()
                        + PrecisionMillis.secondsToMillisHalfUp(line.totalSeconds);
                long deltaVsStayOutMillis = PrecisionMillis.secondsToMillisHalfUp(netGainSeconds);
                long tirePaceGainMillis = PrecisionMillis.secondsToMillisHalfUp(tireGainSeconds);
                long trafficLossMillis = PrecisionMillis.secondsToMillisHalfUp(
                        line.trafficLossSeconds - stayOutLine.trafficLossSeconds);

                long[] gainCurve = new long[remainingLaps];
                for (int i = 0; i < remainingLaps; i++) {
                    gainCurve[i] = PrecisionMillis.secondsToMillisHalfUp(
                            stayOutLine.cumulativeSecondsByLap[i] - line.cumulativeSecondsByLap[i]);
                }

                String label = (pitOffset == 0
                        ? "Box agora (V" + pitLap + ") → "
                        : "Box na V" + pitLap + " → ") + candidate.getNomePtBr();

                StrategyOption option = new StrategyOption(
                        "PIT_L" + pitLap + "_" + candidate.name(),
                        label,
                        false,
                        pitLap,
                        candidate,
                        legal,
                        legal ? null : "Regulamento FIA (BR-SPT-01): ainda faltaria um segundo composto seco.",
                        finishMillis,
                        deltaVsStayOutMillis,
                        0L,
                        tirePaceGainMillis,
                        pitLossForLapMillis,
                        trafficLossMillis,
                        line.rejoinPosition,
                        line.rejoinCarAheadCode,
                        line.rejoinGapAheadMillis,
                        line.rejoinInTraffic,
                        line.cliffRisk,
                        gainCurve
                );
                allEvaluated.add(option);
            }
        }

        // 3. Ordenar e encontrar melhor opção legal
        StrategyOption bestLegalRaw = allEvaluated.stream()
                .filter(StrategyOption::legal)
                .min(Comparator
                        .comparingLong(StrategyOption::projectedFinishTimeMillis)
                        .thenComparing(StrategyOption::stayOut, Comparator.reverseOrder()))
                .orElse(stayOutOption);

        long bestFinishMillis = bestLegalRaw.projectedFinishTimeMillis();

        List<StrategyOption> withBestDelta = allEvaluated.stream()
                .map(opt -> opt.withDeltaVsBest(bestFinishMillis))
                .toList();

        StrategyOption bestOption = withBestDelta.stream()
                .filter(opt -> opt.id().equals(bestLegalRaw.id()))
                .findFirst()
                .orElseThrow();
        StrategyOption stayOutWithDelta = withBestDelta.stream()
                .filter(StrategyOption::stayOut)
                .findFirst()
                .orElseThrow();

        // 4. Selecionar tabela enxuta e relevante de opções para exibição
        List<StrategyOption> highlightedOptions = selectHighlightedOptions(
                withBestDelta, stayOutWithDelta, bestOption, nextLap);

        // 5. Calcular janela de parada (voltas dentro de 1,500 s da melhor parada)
        int windowStart = 0;
        int windowEnd = 0;
        if (!bestOption.stayOut() && bestOption.newCompound() != null) {
            TireCompound targetComp = bestOption.newCompound();
            windowStart = bestOption.pitLap();
            windowEnd = bestOption.pitLap();
            for (StrategyOption opt : withBestDelta) {
                if (!opt.stayOut() && opt.legal() && opt.newCompound() == targetComp
                        && opt.deltaVsBestMillis() <= PIT_WINDOW_TOLERANCE_MILLIS) {
                    windowStart = Math.min(windowStart, opt.pitLap());
                    windowEnd = Math.max(windowEnd, opt.pitLap());
                }
            }
        }

        // 6. Avaliar Undercut vs Overcut contra o rival selecionado (em distância igual)
        UndercutOvercutAnalysis undercutOvercut = null;
        if (rivalCar != null && rivalCar.carNumber() != targetCar.carNumber()) {
            TireCompound evalCompound = bestOption.newCompound() != null
                    ? bestOption.newCompound()
                    : chooseBestLegalCompoundForImmediateStop(withBestDelta, nextLap);
            undercutOvercut = evaluateUndercutOvercut(
                    circuit, evaluationState, greenState, targetCar, rivalCar,
                    otherCars, remainingLaps, completedLaps, effectiveNeutralLaps,
                    effectiveWearFactor, cleanAirReferenceMode, customServiceMillis, evalCompound);
        }

        // 7. Montar alertas ativos (Cliff, Combustível Parque Fechado, Regra dos 2 Compostos, Tráfego)
        List<String> alerts = buildAlerts(
                circuit, targetCar, remainingLaps, effectiveNeutralLaps,
                evaluationState, stayOutLegal, bestOption, undercutOvercut);

        // 8. Determinar chamada tática, risco e explicação matemática em português
        CallType callType;
        String headline;
        long expectedGainMillis;
        if (activeFlag == FlagStatus.RED) {
            callType = CallType.RED_FLAG_SUSPENDED;
            headline = "CORRIDA SUSPENSA — BANDEIRA VERMELHA";
            expectedGainMillis = bestOption.deltaVsStayOutMillis();
        } else if (bestOption.stayOut()) {
            callType = CallType.STAY_OUT;
            headline = "FICAR NA PISTA (" + targetCar.currentCompound().getNomePtBr().toUpperCase(PT_BR) + ")";
            StrategyOption bestPit = withBestDelta.stream()
                    .filter(o -> !o.stayOut() && o.legal())
                    .min(Comparator.comparingLong(StrategyOption::projectedFinishTimeMillis))
                    .orElse(bestOption);
            expectedGainMillis = bestPit.projectedFinishTimeMillis() - bestOption.projectedFinishTimeMillis();
        } else if (bestOption.pitLap() == nextLap) {
            callType = CallType.BOX_THIS_LAP;
            headline = "BOX NESTA VOLTA → " + bestOption.newCompound().getNomePtBr().toUpperCase(PT_BR);
            expectedGainMillis = stayOutLegal
                    ? bestOption.deltaVsStayOutMillis()
                    : computeGainOverSecondBestLegal(withBestDelta, bestOption);
        } else if (bestOption.pitLap() <= nextLap + 2) {
            callType = CallType.PIT_WINDOW_OPEN;
            headline = "JANELA DE BOX ABERTA (V" + bestOption.pitLap() + ") → "
                    + bestOption.newCompound().getNomePtBr().toUpperCase(PT_BR);
            expectedGainMillis = stayOutLegal
                    ? bestOption.deltaVsStayOutMillis()
                    : computeGainOverSecondBestLegal(withBestDelta, bestOption);
        } else {
            callType = CallType.STAY_OUT;
            headline = "ESTENDER STINT — BOX NA V" + bestOption.pitLap() + " → "
                    + bestOption.newCompound().getNomePtBr().toUpperCase(PT_BR);
            expectedGainMillis = stayOutLegal
                    ? bestOption.deltaVsStayOutMillis()
                    : computeGainOverSecondBestLegal(withBestDelta, bestOption);
        }

        RiskLevel riskLevel = assessRisk(targetCar, stayOutLegal, bestOption, activeFlag, alerts);
        String explanation = buildExplanationPtBr(
                circuit, activeFlag, targetCar, nextLap, remainingLaps,
                stayOutLegal, bestOption, withBestDelta, undercutOvercut);
        String mathBreakdown = buildMathBreakdownPtBr(
                activeFlag, stayOutLegal, bestOption, withBestDelta, nextLap);

        long elapsedMicros = Math.max(1L, (System.nanoTime() - startNanos) / 1_000L);

        return new StrategyRecommendation(
                callType,
                headline,
                bestOption.newCompound(),
                bestOption.pitLap(),
                windowStart,
                windowEnd,
                expectedGainMillis,
                stayOutLegal,
                riskLevel,
                explanation,
                mathBreakdown,
                highlightedOptions,
                bestOption,
                stayOutWithDelta,
                undercutOvercut,
                alerts,
                elapsedMicros
        );
    }

    private StrategyRecommendation buildFinishedRecommendation(CarStateSnapshot targetCar, long startNanos) {
        long elapsedMicros = Math.max(1L, (System.nanoTime() - startNanos) / 1_000L);
        StrategyOption finalOpt = new StrategyOption(
                "FINISHED", "Corrida encerrada", true, 0, null,
                targetCar.hasFulfilledDryCompoundRule(),
                targetCar.hasFulfilledDryCompoundRule() ? null : "Infração FIA: apenas 1 composto seco utilizado.",
                targetCar.totalTimeMillis(), 0L, 0L, 0L, 0L, 0L,
                targetCar.position(), null, Long.MAX_VALUE, false, false, new long[0]
        );
        List<String> alerts = new ArrayList<>();
        if (!targetCar.hasFulfilledDryCompoundRule()) {
            alerts.add("INFRAÇÃO FIA (BR-SPT-01): Corrida concluída sem usar 2 compostos secos distintos.");
        }
        if (FuelPhysicsModel.isParcFermeReserveEndangered(targetCar.fuelRemainingKg())) {
            alerts.add(String.format(PT_BR,
                    "PARQUE FECHADO (BR-SPT-03): Combustível final (%.3f kg) abaixo de 0,800 kg.",
                    targetCar.fuelRemainingKg()));
        }
        return new StrategyRecommendation(
                CallType.RACE_FINISHED,
                "BANDEIRA QUADRICULADA — P" + targetCar.position() + " (" + targetCar.driverCode() + ")",
                null, 0, 0, 0, 0L,
                targetCar.hasFulfilledDryCompoundRule(),
                alerts.isEmpty() ? RiskLevel.BAIXO : RiskLevel.CRITICO,
                String.format(PT_BR,
                        "%s concluiu a prova em P%d após %d parada(s), com combustível restante de %.2f kg.",
                        targetCar.driverName(), targetCar.position(),
                        targetCar.pitStopsCompleted(), targetCar.fuelRemainingKg()),
                "Prova encerrada • Tempo total: " + PrecisionMillis.formatLapTime(targetCar.totalTimeMillis()),
                List.of(finalOpt), finalOpt, finalOpt, null, alerts, elapsedMicros
        );
    }

    private SimulatedLine simulateStintLine(
            CircuitProfile circuit,
            SessionState currentState,
            SessionState greenState,
            CarStateSnapshot car,
            int remainingLaps,
            int effectiveNeutralLaps,
            double effectiveWearFactor,
            boolean cleanAirReferenceMode,
            RivalProjection rivalProjection,
            int pitOffset,
            TireCompound newCompound,
            long pitLossMillis
    ) {
        TireCompound activeCompound = car.currentCompound();
        TireDegradationStrategy strategy = TireStrategyFactory.forCompound(activeCompound);
        int tireAge = car.tireAgeLaps();
        double fuelKg = car.fuelRemainingKg();
        double initialFuelKg = car.initialFuelKg();

        double baseLapSec = (circuit.baseLapTimeMillis() + car.basePaceOffsetMillis()) / 1000.0;
        double cumTotalSec = 0.0;
        double pureTrackSec = 0.0;
        double trafficLossSec = 0.0;
        double[] cumByLap = new double[remainingLaps];
        boolean cliffRisk = false;

        int rejoinPosition = car.position();
        String rejoinAheadCode = null;
        long rejoinGapAheadMillis = Long.MAX_VALUE;
        boolean rejoinInTraffic = false;

        double startTimeSec = car.totalTimeMillis() / 1000.0;

        for (int i = 0; i < remainingLaps; i++) {
            SessionState lapState = (i < effectiveNeutralLaps) ? currentState : greenState;
            boolean isPitLap = (pitOffset == i && newCompound != null);
            double pitCostThisLapSec = 0.0;

            if (isPitLap) {
                pitCostThisLapSec = pitLossMillis / 1000.0;
                activeCompound = newCompound;
                strategy = TireStrategyFactory.forCompound(activeCompound);
                tireAge = 0;

                // Projetar posição de retorno à pista imediatamente na saída dos boxes
                double exitElapsedSec = startTimeSec + cumTotalSec + pitCostThisLapSec;
                RejoinSlot slot = rivalProjection.evaluateRejoinAtLapStart(i, exitElapsedSec);
                rejoinPosition = slot.position;
                rejoinAheadCode = slot.carAheadCode;
                rejoinGapAheadMillis = slot.gapAheadMillis;
                rejoinInTraffic = !cleanAirReferenceMode && WakePhysicsModel.isInDirtyAir(slot.gapAheadMillis);
            }

            if (strategy.isAtOrPastCliff(tireAge)) {
                cliffRisk = true;
            }

            double fuelDeltaSec = FuelPhysicsModel.calculateMassDeltaSeconds(
                    initialFuelKg, fuelKg, circuit.fuelEffectMillisPerKg());

            double trackLapSec;
            double lapTrafficSec = 0.0;
            double wakeWearMult = 1.0;

            if (lapState.isNeutralized()) {
                double tireDeltaSec = strategy.calculateLapDeltaSeconds(
                        tireAge, effectiveWearFactor * lapState.getTireWearMultiplier(), isPitLap);
                trackLapSec = (baseLapSec + fuelDeltaSec) * lapState.getLapPaceMultiplier()
                        + tireDeltaSec * 0.25;
            } else {
                // Em modo de tráfego, verifica proximidade do carro imediatamente à frente
                double currentAbsTimeSec = startTimeSec + cumTotalSec + pitCostThisLapSec;
                long gapAheadMillis = Long.MAX_VALUE;
                double rivalAheadLapSec = Double.POSITIVE_INFINITY;

                if (!cleanAirReferenceMode) {
                    RivalSlot ahead = rivalProjection.findClosestAheadAtLapStart(i, currentAbsTimeSec);
                    if (ahead != null) {
                        gapAheadMillis = ahead.gapAheadMillis;
                        rivalAheadLapSec = ahead.lapDurationSec;
                        wakeWearMult = WakePhysicsModel.calculateThermalWearMultiplier(gapAheadMillis);
                    }
                }

                double cleanTireDeltaSec = strategy.calculateLapDeltaSeconds(
                        tireAge, effectiveWearFactor * wakeWearMult, isPitLap);
                double cleanLapSec = baseLapSec + fuelDeltaSec + cleanTireDeltaSec;

                if (!cleanAirReferenceMode && WakePhysicsModel.isInDirtyAir(gapAheadMillis)) {
                    double aeroLoss = WakePhysicsModel.calculateAeroLossSeconds(
                            gapAheadMillis, circuit.dirtyAirPenaltyMillis());
                    double drsGain = WakePhysicsModel.calculateDrsGainSeconds(
                            gapAheadMillis, true, car.completedLaps() + i, circuit.drsGainMillis());
                    double paceAdvantage = rivalAheadLapSec - cleanLapSec;
                    double requiredDelta = circuit.overtakingDeltaMillis() / 1000.0;

                    if (paceAdvantage > 0.0 && (paceAdvantage + drsGain) < requiredDelta) {
                        // Preso atrás de carro mais lento no trem de tráfego
                        double heldUpLapSec = Math.max(cleanLapSec + aeroLoss,
                                rivalAheadLapSec - Math.max(0.0, (gapAheadMillis - 600L) / 1000.0));
                        lapTrafficSec = Math.max(aeroLoss, heldUpLapSec - cleanLapSec);
                    } else {
                        lapTrafficSec = Math.max(0.0, aeroLoss - (drsGain * 0.40));
                    }
                }

                trackLapSec = cleanLapSec + lapTrafficSec;
            }

            pureTrackSec += (trackLapSec - lapTrafficSec);
            trafficLossSec += lapTrafficSec;
            cumTotalSec += pitCostThisLapSec + trackLapSec;
            cumByLap[i] = cumTotalSec;

            fuelKg = Math.max(0.0, fuelKg - FuelPhysicsModel.calculateLapBurnKg(
                    circuit.baseFuelBurnPerLapKg(), lapState));
            tireAge++;
        }

        return new SimulatedLine(
                cumTotalSec, pureTrackSec, trafficLossSec, cumByLap,
                rejoinPosition, rejoinAheadCode, rejoinGapAheadMillis, rejoinInTraffic, cliffRisk);
    }

    private RivalProjection projectRivals(
            CircuitProfile circuit,
            SessionState currentState,
            SessionState greenState,
            List<CarStateSnapshot> otherCars,
            int remainingLaps,
            int effectiveNeutralLaps,
            double effectiveWearFactor
    ) {
        int n = otherCars.size();
        String[] codes = new String[n];
        double[][] lapStartAbsSec = new double[n][remainingLaps];
        double[][] lapDurationSec = new double[n][remainingLaps];

        for (int r = 0; r < n; r++) {
            CarStateSnapshot rival = otherCars.get(r);
            codes[r] = rival.driverCode();
            TireDegradationStrategy strat = TireStrategyFactory.forCompound(rival.currentCompound());
            int age = rival.tireAgeLaps();
            double fuel = rival.fuelRemainingKg();
            double absTime = rival.totalTimeMillis() / 1000.0;
            double baseLap = (circuit.baseLapTimeMillis() + rival.basePaceOffsetMillis()) / 1000.0;

            for (int i = 0; i < remainingLaps; i++) {
                lapStartAbsSec[r][i] = absTime;
                SessionState lapState = (i < effectiveNeutralLaps) ? currentState : greenState;
                double fuelDelta = FuelPhysicsModel.calculateMassDeltaSeconds(
                        rival.initialFuelKg(), fuel, circuit.fuelEffectMillisPerKg());
                double tireDelta = strat.calculateLapDeltaSeconds(
                        age, effectiveWearFactor * lapState.getTireWearMultiplier(), false);
                double lapSec = lapState.isNeutralized()
                        ? (baseLap + fuelDelta) * lapState.getLapPaceMultiplier() + tireDelta * 0.25
                        : baseLap + fuelDelta + tireDelta;
                lapDurationSec[r][i] = lapSec;
                absTime += lapSec;
                fuel = Math.max(0.0, fuel - FuelPhysicsModel.calculateLapBurnKg(
                        circuit.baseFuelBurnPerLapKg(), lapState));
                age++;
            }
        }
        return new RivalProjection(codes, lapStartAbsSec, lapDurationSec);
    }

    private UndercutOvercutAnalysis evaluateUndercutOvercut(
            CircuitProfile circuit,
            SessionState currentState,
            SessionState greenState,
            CarStateSnapshot target,
            CarStateSnapshot rival,
            List<CarStateSnapshot> otherCars,
            int remainingLaps,
            int completedLaps,
            int effectiveNeutralLaps,
            double effectiveWearFactor,
            boolean cleanAirReferenceMode,
            long customServiceMillis,
            TireCompound targetPitCompound
    ) {
        int horizonLaps = Math.min(remainingLaps, Math.max(1, Math.min(3, remainingLaps)));
        int comparisonLap = completedLaps + horizonLaps;
        long immediatePitLoss = circuit.effectivePitLossMillis(currentState.getFlagStatus(), customServiceMillis);
        long greenPitLoss = circuit.effectivePitLossMillis(FlagStatus.GREEN, customServiceMillis);
        TireCompound rivalNextCompound = chooseRivalResponseCompound(rival, remainingLaps);

        RivalProjection otherRivals = projectRivals(
                circuit, currentState, greenState,
                otherCars.stream().filter(c -> c.carNumber() != rival.carNumber()).toList(),
                horizonLaps, effectiveNeutralLaps, effectiveWearFactor);

        // 1. UNDERCUT: Target para na volta imediata (offset 0); Rival para na volta seguinte (offset 1, se houver >= 2 voltas)
        int rivalResponseOffset = horizonLaps >= 2 ? 1 : -1;
        SimulatedLine targetUndercut = simulateStintLine(
                circuit, currentState, greenState, target,
                horizonLaps, effectiveNeutralLaps, effectiveWearFactor,
                cleanAirReferenceMode, otherRivals,
                0, targetPitCompound, immediatePitLoss);
        SimulatedLine rivalAfterTargetUndercut = simulateStintLine(
                circuit, currentState, greenState, rival,
                horizonLaps, effectiveNeutralLaps, effectiveWearFactor,
                true, otherRivals,
                rivalResponseOffset, rivalResponseOffset >= 0 ? rivalNextCompound : null,
                rivalResponseOffset >= 0 ? greenPitLoss : 0L);

        long currentGapMillis = target.totalTimeMillis() - rival.totalTimeMillis();
        long targetUcFinish = target.totalTimeMillis()
                + PrecisionMillis.secondsToMillisHalfUp(targetUndercut.totalSeconds);
        long rivalUcFinish = rival.totalTimeMillis()
                + PrecisionMillis.secondsToMillisHalfUp(rivalAfterTargetUndercut.totalSeconds);
        long ucProjectedGapAfter = targetUcFinish - rivalUcFinish;
        long ucDelta = currentGapMillis - ucProjectedGapAfter; // >0 = target ganhou tempo sobre o rival
        boolean ucOvertakes = ucProjectedGapAfter < 0L;

        boolean trafficCompromised = !cleanAirReferenceMode
                && WakePhysicsModel.isSeverelyBlocked(targetUndercut.rejoinGapAheadMillis);
        String blockingCar = trafficCompromised ? targetUndercut.rejoinCarAheadCode : null;

        int ucConfidence = computeProbabilityPercent(-ucProjectedGapAfter, trafficCompromised);

        // 2. OVERCUT: Rival para na volta imediata (offset 0); Target fica fora em ar limpo e para em offset 1 (se >= 2 voltas)
        int targetResponseOffset = horizonLaps >= 2 ? 1 : -1;
        SimulatedLine rivalImmediate = simulateStintLine(
                circuit, currentState, greenState, rival,
                horizonLaps, effectiveNeutralLaps, effectiveWearFactor,
                true, otherRivals,
                0, rivalNextCompound, immediatePitLoss);
        SimulatedLine targetOvercut = simulateStintLine(
                circuit, currentState, greenState, target,
                horizonLaps, effectiveNeutralLaps, effectiveWearFactor,
                cleanAirReferenceMode, otherRivals,
                targetResponseOffset, targetResponseOffset >= 0 ? targetPitCompound : null,
                targetResponseOffset >= 0 ? greenPitLoss : 0L);

        long targetOcFinish = target.totalTimeMillis()
                + PrecisionMillis.secondsToMillisHalfUp(targetOvercut.totalSeconds);
        long rivalOcFinish = rival.totalTimeMillis()
                + PrecisionMillis.secondsToMillisHalfUp(rivalImmediate.totalSeconds);
        long ocProjectedGapAfter = targetOcFinish - rivalOcFinish;
        long ocDelta = currentGapMillis - ocProjectedGapAfter;
        boolean ocOvertakes = ocProjectedGapAfter < 0L;
        int ocConfidence = computeProbabilityPercent(-ocProjectedGapAfter, false);

        String recommendedTactic;
        String explanation;
        if (trafficCompromised) {
            recommendedTactic = ocOvertakes || ocDelta > ucDelta ? "OVERCUT (TRÁFEGO NO UNDERCUT)" : "ESTENDER STINT";
            explanation = String.format(PT_BR,
                    "Undercut comprometido por tráfego: retorno projetado a %s atrás de %s. "
                            + "Overcut na mesma distância (V%d) rende %s.",
                    PrecisionMillis.formatExactSeconds3(targetUndercut.rejoinGapAheadMillis),
                    blockingCar != null ? blockingCar : "tráfego",
                    comparisonLap,
                    PrecisionMillis.formatSignedSeconds3(ocDelta));
        } else if (ucOvertakes && (!ocOvertakes || ucDelta >= ocDelta)) {
            recommendedTactic = currentGapMillis > 0 ? "UNDERCUT RECOMENDADO" : "COBRIR UNDERCUT";
            explanation = String.format(PT_BR,
                    "Parando agora com %s contra %s (comparação até V%d), o ganho líquido é %s, "
                            + "projetando %s à frente por %s (confiança %d%%).",
                    targetPitCompound.getNomePtBr(), rival.driverCode(), comparisonLap,
                    PrecisionMillis.formatSignedSeconds3(ucDelta), target.driverCode(),
                    PrecisionMillis.formatExactSeconds3(Math.abs(ucProjectedGapAfter)), ucConfidence);
        } else if (ocOvertakes || ocDelta > ucDelta + 200L) {
            recommendedTactic = "OVERCUT FAVORÁVEL";
            explanation = String.format(PT_BR,
                    "Permanecer em ar limpo supera o undercut em distância igual (V%d): Overcut %s vs Undercut %s.",
                    comparisonLap,
                    PrecisionMillis.formatSignedSeconds3(ocDelta),
                    PrecisionMillis.formatSignedSeconds3(ucDelta));
        } else {
            recommendedTactic = "MANTER RITMO";
            explanation = String.format(PT_BR,
                    "Diferença atual de %s para %s não é revertida na janela imediata (V%d): "
                            + "Undercut %s | Overcut %s.",
                    PrecisionMillis.formatSignedSeconds3(currentGapMillis), rival.driverCode(), comparisonLap,
                    PrecisionMillis.formatSignedSeconds3(ucDelta),
                    PrecisionMillis.formatSignedSeconds3(ocDelta));
        }

        return new UndercutOvercutAnalysis(
                target.driverCode(),
                rival.driverCode(),
                currentGapMillis,
                targetPitCompound,
                ucDelta,
                ucProjectedGapAfter,
                ucOvertakes,
                ucConfidence,
                ocDelta,
                ocProjectedGapAfter,
                ocOvertakes,
                ocConfidence,
                recommendedTactic,
                trafficCompromised,
                blockingCar,
                comparisonLap,
                explanation
        );
    }

    private TireCompound chooseRivalResponseCompound(CarStateSnapshot rival, int remainingLaps) {
        if (!rival.hasFulfilledDryCompoundRule()) {
            for (TireCompound c : List.of(TireCompound.MEDIUM, TireCompound.HARD, TireCompound.SOFT)) {
                if (!rival.usedDryCompounds().contains(c)) {
                    return c;
                }
            }
        }
        if (remainingLaps <= 15) {
            return TireCompound.SOFT;
        }
        return remainingLaps <= 28 ? TireCompound.MEDIUM : TireCompound.HARD;
    }

    private TireCompound chooseBestLegalCompoundForImmediateStop(List<StrategyOption> options, int nextLap) {
        return options.stream()
                .filter(o -> !o.stayOut() && o.legal() && o.pitLap() == nextLap)
                .min(Comparator.comparingLong(StrategyOption::projectedFinishTimeMillis))
                .map(StrategyOption::newCompound)
                .orElse(TireCompound.SOFT);
    }

    private int computeProbabilityPercent(long marginAheadMillis, boolean trafficCompromised) {
        double z = marginAheadMillis / 700.0;
        double prob = 1.0 / (1.0 + Math.exp(-z));
        if (trafficCompromised) {
            prob *= 0.45;
        }
        return (int) Math.max(5L, Math.min(95L, Math.round(prob * 100.0)));
    }

    private List<StrategyOption> selectHighlightedOptions(
            List<StrategyOption> all,
            StrategyOption stayOut,
            StrategyOption best,
            int nextLap
    ) {
        Map<String, StrategyOption> picked = new LinkedHashMap<>();
        picked.put(best.id(), best);
        picked.put(stayOut.id(), stayOut);

        // Incluir as 3 opções imediatas (Macio, Médio, Duro) na volta atual
        for (TireCompound c : TireCompound.values()) {
            all.stream()
                    .filter(o -> !o.stayOut() && o.pitLap() == nextLap && o.newCompound() == c)
                    .findFirst()
                    .ifPresent(opt -> picked.putIfAbsent(opt.id(), opt));
        }

        // Incluir a melhor parada legal para cada composto em qualquer volta
        for (TireCompound c : TireCompound.values()) {
            all.stream()
                    .filter(o -> !o.stayOut() && o.legal() && o.newCompound() == c)
                    .min(Comparator.comparingLong(StrategyOption::projectedFinishTimeMillis))
                    .ifPresent(opt -> picked.putIfAbsent(opt.id(), opt));
        }

        return picked.values().stream()
                .sorted(Comparator
                        .comparing(StrategyOption::legal, Comparator.reverseOrder())
                        .thenComparingLong(StrategyOption::projectedFinishTimeMillis))
                .toList();
    }

    private long computeGainOverSecondBestLegal(List<StrategyOption> all, StrategyOption best) {
        return all.stream()
                .filter(o -> o.legal() && !o.id().equals(best.id()))
                .min(Comparator.comparingLong(StrategyOption::projectedFinishTimeMillis))
                .map(second -> second.projectedFinishTimeMillis() - best.projectedFinishTimeMillis())
                .orElse(0L);
    }

    private List<String> buildAlerts(
            CircuitProfile circuit,
            CarStateSnapshot target,
            int remainingLaps,
            int effectiveNeutralLaps,
            SessionState evalState,
            boolean stayOutLegal,
            StrategyOption bestOption,
            UndercutOvercutAnalysis undercut
    ) {
        List<String> alerts = new ArrayList<>();
        TireDegradationStrategy currentStrat = TireStrategyFactory.forCompound(target.currentCompound());
        if (currentStrat.isAtOrPastCliff(target.tireAgeLaps())) {
            double deg = currentStrat.calculateLapDegradationSeconds(target.tireAgeLaps(), 1.0);
            alerts.add(String.format(PT_BR,
                    "CLIFF TÉRMICO (BR-STR-03): %s com %d voltas (limiar %d v • perda > %.2f s/volta).",
                    target.currentCompound().getNomePtBr(), target.tireAgeLaps(),
                    currentStrat.getCliffLap(), deg));
        } else if (target.tireAgeLaps() >= currentStrat.getCliffLap() - 2) {
            alerts.add(String.format(PT_BR,
                    "AVISO DE DESGASTE: %s a %d volta(s) do cliff térmico (%d v).",
                    target.currentCompound().getNomePtBr(),
                    currentStrat.getCliffLap() - target.tireAgeLaps(),
                    currentStrat.getCliffLap()));
        }

        double projectedFinishFuel = FuelPhysicsModel.projectFinishFuelKg(
                target.fuelRemainingKg(), remainingLaps, circuit.baseFuelBurnPerLapKg(),
                effectiveNeutralLaps, evalState);
        if (FuelPhysicsModel.isParcFermeReserveEndangered(projectedFinishFuel)) {
            double savingNeeded = FuelPhysicsModel.requiredSavingPerLapKg(projectedFinishFuel, remainingLaps);
            alerts.add(String.format(PT_BR,
                    "COMBUSTÍVEL CRÍTICO (BR-SPT-03): projeção final %.3f kg < 0,800 kg (Parque Fechado). "
                            + "Lift & Coast: economizar %.3f kg/volta.",
                    projectedFinishFuel, savingNeeded));
        }

        if (!stayOutLegal) {
            alerts.add("PARADA OBRIGATÓRIA (BR-SPT-01): Apenas 1 composto seco utilizado — obrigatório montar composto distinto.");
        }

        if (undercut != null && undercut.trafficCompromised()) {
            alerts.add("TRÁFEGO NO RETORNO (BR-STR-02): Parar agora devolve o carro bloqueado atrás de "
                    + (undercut.trafficBlockingCarCode() != null ? undercut.trafficBlockingCarCode() : "tráfego") + ".");
        } else if (!bestOption.stayOut() && bestOption.rejoinInTraffic()) {
            alerts.add("ATENÇÃO DE AR SUJO: Retorno projetado em P" + bestOption.projectedRejoinPosition()
                    + " dentro de 1,2 s de " + bestOption.rejoinCarAheadCode() + ".");
        }

        return alerts;
    }

    private RiskLevel assessRisk(
            CarStateSnapshot target,
            boolean stayOutLegal,
            StrategyOption bestOption,
            FlagStatus flag,
            List<String> alerts
    ) {
        if (flag == FlagStatus.RED) {
            return RiskLevel.MODERADO;
        }
        TireDegradationStrategy strat = TireStrategyFactory.forCompound(target.currentCompound());
        if (strat.isAtOrPastCliff(target.tireAgeLaps()) || target.fuelReserveWarning() || !stayOutLegal) {
            return RiskLevel.CRITICO;
        }
        if (bestOption.rejoinInTraffic() || bestOption.cliffRisk()) {
            return RiskLevel.ALTO;
        }
        if (!alerts.isEmpty() || Math.abs(bestOption.deltaVsStayOutMillis()) < 1_000L) {
            return RiskLevel.MODERADO;
        }
        return RiskLevel.BAIXO;
    }

    private String buildExplanationPtBr(
            CircuitProfile circuit,
            FlagStatus activeFlag,
            CarStateSnapshot target,
            int nextLap,
            int remainingLaps,
            boolean stayOutLegal,
            StrategyOption bestOption,
            List<StrategyOption> all,
            UndercutOvercutAnalysis undercut
    ) {
        if (activeFlag == FlagStatus.RED) {
            return "Sessão suspensa sob Bandeira Vermelha. Progressão de voltas, consumo e desgaste pausados até a relargada.";
        }
        if (!stayOutLegal) {
            return String.format(PT_BR,
                    "Ficar na pista é ilegal pelo regulamento FIA (BR-SPT-01). Melhor parada legal: Volta %d → %s "
                            + "(retorno projetado em P%d).",
                    bestOption.pitLap(), bestOption.newCompound().getNomePtBr(), bestOption.projectedRejoinPosition());
        }
        if (bestOption.stayOut()) {
            StrategyOption bestImmediatePit = all.stream()
                    .filter(o -> !o.stayOut() && o.legal() && o.pitLap() == nextLap)
                    .min(Comparator.comparingLong(StrategyOption::projectedFinishTimeMillis))
                    .orElse(null);
            if (bestImmediatePit != null) {
                long lossIfBoxing = -bestImmediatePit.deltaVsStayOutMillis();
                return String.format(PT_BR,
                        "Permanecer na pista com %s (%d v) vence por %s em %d voltas restantes. "
                                + "Parar agora para %s gera ganho de pneu de %s, insuficiente para cobrir a perda de pit (%s) sob %s.",
                        target.currentCompound().getNomePtBr(),
                        target.tireAgeLaps(),
                        PrecisionMillis.formatExactSeconds3(lossIfBoxing),
                        remainingLaps,
                        bestImmediatePit.newCompound().getNomePtBr(),
                        PrecisionMillis.formatSignedSeconds3(bestImmediatePit.tirePaceGainMillis()),
                        PrecisionMillis.formatExactSeconds3(bestImmediatePit.pitLossCostMillis()),
                        activeFlag.getNomePtBr());
            }
            return "Permanecer na pista minimiza o tempo total até a bandeira quadriculada.";
        }

        if (bestOption.pitLap() == nextLap) {
            String trafficNote = bestOption.rejoinInTraffic()
                    ? " Atenção: retorno em ar sujo atrás de " + bestOption.rejoinCarAheadCode() + "."
                    : " Retorno projetado em ar limpo na P" + bestOption.projectedRejoinPosition() + ".";
            return String.format(PT_BR,
                    "Parar agora sob %s (%s) economiza %s até a bandeira quadriculada (%d voltas restantes). "
                            + "O ritmo do %s novo (%s) supera com folga a perda no pit de %s.%s",
                    activeFlag.getNomePtBr(),
                    circuit.displayNameWithSeason(),
                    PrecisionMillis.formatSignedSeconds3(bestOption.deltaVsStayOutMillis()),
                    remainingLaps,
                    bestOption.newCompound().getNomePtBr(),
                    PrecisionMillis.formatSignedSeconds3(bestOption.tirePaceGainMillis()),
                    PrecisionMillis.formatExactSeconds3(bestOption.pitLossCostMillis()),
                    trafficNote);
        }

        String extra = (undercut != null && undercut.trafficCompromised())
                ? " Parar antes compromete o retorno em tráfego (" + undercut.trafficBlockingCarCode() + ")."
                : "";
        return String.format(PT_BR,
                "Melhor estratégia é estender o stint atual e parar na Volta %d para %s, ganhando %s sobre ficar fora "
                        + "(retorno projetado em P%d).%s",
                bestOption.pitLap(), bestOption.newCompound().getNomePtBr(),
                PrecisionMillis.formatSignedSeconds3(bestOption.deltaVsStayOutMillis()),
                bestOption.projectedRejoinPosition(), extra);
    }

    private String buildMathBreakdownPtBr(
            FlagStatus activeFlag,
            boolean stayOutLegal,
            StrategyOption bestOption,
            List<StrategyOption> all,
            int nextLap
    ) {
        StrategyOption referencePit = !bestOption.stayOut()
                ? bestOption
                : all.stream()
                        .filter(o -> !o.stayOut() && o.legal() && o.pitLap() == nextLap)
                        .min(Comparator.comparingLong(StrategyOption::projectedFinishTimeMillis))
                        .orElse(null);

        if (referencePit == null) {
            return "Sem paradas alternativas disponíveis nesta volta.";
        }
        String prefix = referencePit.pitLap() == nextLap
                ? "Box agora (" + referencePit.newCompound().getNomePtBr() + ", " + activeFlag.getSiglaPtBr() + ")"
                : "Box V" + referencePit.pitLap() + " (" + referencePit.newCompound().getNomePtBr() + ", VERDE)";
        String legality = stayOutLegal ? "" : " • Ficar fora ILEGAL (BR-SPT-01)";
        return String.format(PT_BR,
                "%s: Pneus %s | Pit -%s | Tráf. %s | Saldo: %s%s",
                prefix,
                PrecisionMillis.formatSignedSeconds3(referencePit.tirePaceGainMillis()),
                PrecisionMillis.formatExactSeconds3(referencePit.pitLossCostMillis()),
                PrecisionMillis.formatSignedSeconds3(-referencePit.trafficLossMillis()),
                PrecisionMillis.formatSignedSeconds3(referencePit.deltaVsStayOutMillis()),
                legality);
    }

    private record SimulatedLine(
            double totalSeconds,
            double pureTrackSeconds,
            double trafficLossSeconds,
            double[] cumulativeSecondsByLap,
            int rejoinPosition,
            String rejoinCarAheadCode,
            long rejoinGapAheadMillis,
            boolean rejoinInTraffic,
            boolean cliffRisk
    ) {
    }

    private record RejoinSlot(int position, String carAheadCode, long gapAheadMillis) {
    }

    private record RivalSlot(String code, long gapAheadMillis, double lapDurationSec) {
    }

    private static final class RivalProjection {
        private final String[] codes;
        private final double[][] lapStartAbsSec;
        private final double[][] lapDurationSec;

        RivalProjection(String[] codes, double[][] lapStartAbsSec, double[][] lapDurationSec) {
            this.codes = codes;
            this.lapStartAbsSec = lapStartAbsSec;
            this.lapDurationSec = lapDurationSec;
        }

        RejoinSlot evaluateRejoinAtLapStart(int lapOffset, double targetAbsSec) {
            int aheadCount = 0;
            String closestCode = null;
            double smallestPositiveGapSec = Double.POSITIVE_INFINITY;

            for (int r = 0; r < codes.length; r++) {
                double rivalTime = lapStartAbsSec[r][lapOffset];
                if (rivalTime <= targetAbsSec) {
                    aheadCount++;
                    double gap = targetAbsSec - rivalTime;
                    if (gap < smallestPositiveGapSec) {
                        smallestPositiveGapSec = gap;
                        closestCode = codes[r];
                    }
                }
            }
            long gapMillis = Double.isFinite(smallestPositiveGapSec)
                    ? PrecisionMillis.secondsToMillisHalfUp(smallestPositiveGapSec)
                    : Long.MAX_VALUE;
            return new RejoinSlot(aheadCount + 1, closestCode, gapMillis);
        }

        RivalSlot findClosestAheadAtLapStart(int lapOffset, double targetAbsSec) {
            int bestIdx = -1;
            double smallestGap = Double.POSITIVE_INFINITY;
            for (int r = 0; r < codes.length; r++) {
                double gap = targetAbsSec - lapStartAbsSec[r][lapOffset];
                if (gap > 0.0 && gap < smallestGap) {
                    smallestGap = gap;
                    bestIdx = r;
                }
            }
            if (bestIdx < 0) {
                return null;
            }
            return new RivalSlot(
                    codes[bestIdx],
                    PrecisionMillis.secondsToMillisHalfUp(smallestGap),
                    lapDurationSec[bestIdx][lapOffset]);
        }
    }
}
