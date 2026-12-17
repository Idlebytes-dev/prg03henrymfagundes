package br.com.ifba.simulacao.motor;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.modelo.CarStateSnapshot;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RaceSimulationEngineTest {

    private final CircuitCatalog circuits = CircuitCatalog.loadDefault();
    private final ScenarioCatalog scenarios = new ScenarioCatalog(circuits);

    @Test
    void devePermitirAgendarECancelarBoxEDebitarApenasUmaVezAoExecutar() {
        SimulationConfig cfg = scenarios.requireById(ScenarioCatalog.INTERLAGOS_SC_REFERENCE_ID).defaultConfig();
        RaceSimulationEngine engine = new RaceSimulationEngine(cfg);
        engine.changeFlag(FlagStatus.SC, 0);

        // Agendar e cancelar antes da volta avançar
        RaceSnapshot queued = engine.queuePitStop(16, TireCompound.SOFT);
        assertEquals(TireCompound.SOFT, queued.targetCar().queuedPitCompound());
        assertEquals(61, queued.completedLaps());

        RaceSnapshot cancelled = engine.cancelQueuedPitStop(16);
        assertNull(cancelled.targetCar().queuedPitCompound());
        assertEquals(TireCompound.MEDIUM, cancelled.targetCar().currentCompound());
        assertEquals(17, cancelled.targetCar().tireAgeLaps());

        // Agora confirmar e avançar 1 volta: debita pit SC (11.378 s) exatamente 1 vez
        int stopsBefore = cancelled.targetCar().pitStopsCompleted();
        engine.queuePitStop(16, TireCompound.SOFT);
        RaceSnapshot afterPit = engine.stepLap();

        CarStateSnapshot target = afterPit.targetCar();
        assertEquals(16, target.carNumber());
        assertEquals("LEC", target.driverCode());
        assertEquals(62, afterPit.completedLaps());
        assertEquals(stopsBefore + 1, target.pitStopsCompleted());
        assertEquals(TireCompound.SOFT, target.currentCompound());
        assertEquals(1, target.tireAgeLaps()); // Saiu com 0, completou 1 volta
        assertNull(target.queuedPitCompound());
        assertEquals(1, target.pitHistory().size());
        assertEquals(11_378L, target.pitHistory().getFirst().pitLossMillis());
        assertTrue(target.usedDryCompounds().contains(TireCompound.SOFT));

        // Próxima volta não debita pit novamente e bandeira volta a Verde após relargada
        RaceSnapshot lapAfter = engine.stepLap();
        assertEquals(stopsBefore + 1, lapAfter.targetCar().pitStopsCompleted());
        assertEquals(FlagStatus.GREEN, lapAfter.flagStatus());
        assertEquals(2, lapAfter.targetCar().tireAgeLaps());
    }

    @Test
    void bandeiraVermelhaDeveSuspenderProgressaoEVoltarAoAvancarEmVerde() {
        RaceSimulationEngine engine = new RaceSimulationEngine(
                scenarios.requireById(ScenarioCatalog.INTERLAGOS_SC_REFERENCE_ID).defaultConfig());
        RaceSnapshot red = engine.changeFlag(FlagStatus.RED);
        assertEquals(FlagStatus.RED, red.flagStatus());
        int lapsBefore = red.completedLaps();
        double fuelBefore = red.targetCar().fuelRemainingKg();

        RaceSnapshot attempt = engine.stepLap();
        assertEquals(lapsBefore, attempt.completedLaps());
        assertEquals(fuelBefore, attempt.targetCar().fuelRemainingKg(), 0.0001);

        engine.changeFlag(FlagStatus.GREEN);
        RaceSnapshot resumed = engine.stepLap();
        assertEquals(lapsBefore + 1, resumed.completedLaps());
    }

    @Test
    void resetEReplayDevemProduzirResultadosIdenticosEFinalizarNaVoltaFinal() {
        SimulationConfig cfg = scenarios.requireById(ScenarioCatalog.INTERLAGOS_SC_REFERENCE_ID).defaultConfig();
        RaceSimulationEngine engine = new RaceSimulationEngine(cfg);

        RaceSnapshot firstFinish = runToFinish(engine);
        assertTrue(firstFinish.finished());
        assertEquals(71, firstFinish.completedLaps());
        // Chamar stepLap após o fim não altera o resultado
        assertEquals(firstFinish.totalLaps(), engine.stepLap().completedLaps());

        // Reset e segunda execução determinística
        engine.reset();
        RaceSnapshot secondFinish = runToFinish(engine);

        assertEquals(firstFinish.cars().size(), secondFinish.cars().size());
        for (int i = 0; i < firstFinish.cars().size(); i++) {
            CarStateSnapshot a = firstFinish.cars().get(i);
            CarStateSnapshot b = secondFinish.cars().get(i);
            assertEquals(a.carNumber(), b.carNumber());
            assertEquals(a.position(), b.position());
            assertEquals(a.totalTimeMillis(), b.totalTimeMillis());
            assertEquals(a.tireAgeLaps(), b.tireAgeLaps());
            assertEquals(a.fuelRemainingKg(), b.fuelRemainingKg(), 0.000001);
        }
    }

    @Test
    void deveValidarEntradasInvalidasComMensagensEmPortuguesEPreservarVoltasRestantesAoTrocarCircuito() {
        CircuitProfile interlagos = circuits.requireById("interlagos-2025");
        CircuitProfile marinaBay = circuits.requireById("marina-bay-2025");

        SimulationConfig ref = scenarios.requireById(ScenarioCatalog.INTERLAGOS_SC_REFERENCE_ID).defaultConfig();
        SimulationConfig switched = ref.withCircuitPreservingRemainingLaps(marinaBay);
        assertEquals(10, switched.remainingLaps());
        assertEquals(52, switched.completedLaps());
        assertTrue(SimulationValidator.validate(switched).isEmpty());

        // Configuração com múltiplos erros: volta inválida, carros duplicados, idade > voltas, combustível impossível, pit SC > Verde
        CircuitProfile badPit = interlagos.withCustomPitLosses(20_000L, 25_000L, 22_000L);
        SimulationConfig invalid = new SimulationConfig(
                badPit, "err", "Inválido",
                71, 16, 16, TireCompound.SOFT, 80, Set.of(),
                150.0, -500L, 0L, FlagStatus.GREEN, 0,
                1_000L, 1.0, false, 1.0, SimulationConfig.GridLayoutProfile.STANDARD_RACE
        );
        List<String> errors = SimulationValidator.validate(invalid);
        assertTrue(errors.size() >= 6);
        assertTrue(errors.stream().anyMatch(m -> m.contains("Volta inicial")));
        assertTrue(errors.stream().anyMatch(m -> m.contains("não podem ser o mesmo carro")));
        assertTrue(errors.stream().anyMatch(m -> m.contains("Combustível")));
        assertTrue(errors.stream().anyMatch(m -> m.contains("VSC")));
    }

    @Test
    void todosOsSeisCenariosPreDefinidosDevemValidarEProduzirAlertasReais() {
        for (ScenarioPreset preset : scenarios.listAll()) {
            assertTrue(SimulationValidator.validate(preset.defaultConfig()).isEmpty(),
                    "Cenário inválido: " + preset.id());
            RaceSimulationEngine engine = new RaceSimulationEngine(preset.defaultConfig());
            RaceSnapshot snap = engine.getSnapshot();
            assertEquals(20, snap.cars().size());
            assertNotNull(snap.recommendation());
        }

        // Silverstone Cliff + Combustível deve disparar ambos alertas reais
        RaceSnapshot silverstone = new RaceSimulationEngine(
                scenarios.requireById(ScenarioCatalog.SILVERSTONE_CLIFF_FUEL_ID).defaultConfig()).getSnapshot();
        assertTrue(silverstone.targetCar().atTireCliff());
        assertTrue(silverstone.targetCar().fuelReserveWarning());
        assertTrue(silverstone.recommendation().alerts().stream().anyMatch(a -> a.contains("CLIFF")));
        assertTrue(silverstone.recommendation().alerts().stream().anyMatch(a -> a.contains("COMBUSTÍVEL")));
    }

    private RaceSnapshot runToFinish(RaceSimulationEngine engine) {
        engine.changeFlag(FlagStatus.SC, 0);
        engine.queuePitStop(16, TireCompound.SOFT);
        RaceSnapshot snap = engine.getSnapshot();
        while (!snap.finished()) {
            snap = engine.stepLap();
        }
        return snap;
    }
}
