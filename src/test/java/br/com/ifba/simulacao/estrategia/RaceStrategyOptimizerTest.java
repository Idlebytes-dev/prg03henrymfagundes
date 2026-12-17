package br.com.ifba.simulacao.estrategia;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.modelo.StrategyOption;
import br.com.ifba.simulacao.modelo.StrategyRecommendation;
import br.com.ifba.simulacao.modelo.StrategyRecommendation.CallType;
import br.com.ifba.simulacao.motor.RaceSimulationEngine;
import br.com.ifba.simulacao.motor.ScenarioCatalog;
import br.com.ifba.simulacao.motor.SimulationConfig;
import br.com.ifba.simulacao.motor.SimulationConfig.GridLayoutProfile;
import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RaceStrategyOptimizerTest {

    private final CircuitCatalog circuits = CircuitCatalog.loadDefault();
    private final ScenarioCatalog scenarios = new ScenarioCatalog(circuits);

    @Test
    void interlagosReferenciaDeveFavorecerFicarNaPistaEmVerdeEBoxEmSafetyCarComPrecisaoDeMilissegundo() {
        SimulationConfig config = scenarios.requireById(ScenarioCatalog.INTERLAGOS_SC_REFERENCE_ID).defaultConfig();
        RaceSimulationEngine engine = new RaceSimulationEngine(config);

        // 1. Bandeira Verde: Ficar na pista vence por 5,246 s (Box Macio = -5,246 s)
        RaceSnapshot greenSnap = engine.getSnapshot();
        StrategyRecommendation greenRec = greenSnap.recommendation();
        assertEquals(CallType.STAY_OUT, greenRec.callType());
        assertTrue(greenRec.stayOutLegal());

        StrategyOption greenImmediateSoft = findOption(greenRec, "PIT_L62_SOFT");
        assertEquals(15_554L, greenImmediateSoft.tirePaceGainMillis());
        assertEquals(20_800L, greenImmediateSoft.pitLossCostMillis());
        assertEquals(-5_246L, greenImmediateSoft.deltaVsStayOutMillis());

        // 2. Mudança imediata para Safety Car (sem avançar volta): Box -> Macio ganha +4,176 s
        RaceSnapshot scSnap = engine.changeFlag(FlagStatus.SC, 0);
        assertEquals(61, scSnap.completedLaps());
        StrategyRecommendation scRec = scSnap.recommendation();
        assertEquals(CallType.BOX_THIS_LAP, scRec.callType());
        assertEquals(TireCompound.SOFT, scRec.recommendedCompound());
        assertEquals(62, scRec.recommendedPitLap());
        assertEquals(4_176L, scRec.expectedGainMillis());

        StrategyOption scImmediateSoft = findOption(scRec, "PIT_L62_SOFT");
        assertEquals(15_554L, scImmediateSoft.tirePaceGainMillis());
        assertEquals(11_378L, scImmediateSoft.pitLossCostMillis());
        assertEquals(4_176L, scImmediateSoft.deltaVsStayOutMillis());

        // 3. Apenas a parada imediata recebe desconto SC; parada posterior paga Bandeira Verde
        boolean laterStopPaysGreen = scRec.allOptions().stream()
                .filter(o -> !o.stayOut() && o.pitLap() > 62)
                .allMatch(o -> o.pitLossCostMillis() == 20_800L);
        assertTrue(laterStopPaysGreen, "Paradas futuras devem pagar custo de Bandeira Verde");
    }

    @Test
    void interlagosPneusJovens12VoltasSobScDeveFavorecerFicarNaPistaPor0994s() {
        SimulationConfig config = scenarios.requireById(ScenarioCatalog.INTERLAGOS_YOUNG_TIRES_ID).defaultConfig();
        RaceSimulationEngine engine = new RaceSimulationEngine(config);

        StrategyRecommendation rec = engine.getSnapshot().recommendation();
        assertEquals(CallType.STAY_OUT, rec.callType());

        StrategyOption softNow = findOption(rec, "PIT_L62_SOFT");
        assertEquals(10_384L, softNow.tirePaceGainMillis());
        assertEquals(11_378L, softNow.pitLossCostMillis());
        assertEquals(-994L, softNow.deltaVsStayOutMillis());
    }

    @Test
    void marinaBay17VoltasSobScDeveFavorecerFicarNaPistaPor0364s() {
        SimulationConfig config = scenarios.requireById(ScenarioCatalog.MARINA_BAY_SC_LONG_PIT_ID).defaultConfig();
        RaceSimulationEngine engine = new RaceSimulationEngine(config);

        StrategyRecommendation rec = engine.getSnapshot().recommendation();
        assertEquals(CallType.STAY_OUT, rec.callType());

        StrategyOption softNow = findOption(rec, "PIT_L53_SOFT");
        assertEquals(15_554L, softNow.tirePaceGainMillis());
        assertEquals(15_918L, softNow.pitLossCostMillis());
        assertEquals(-364L, softNow.deltaVsStayOutMillis());
    }

    @Test
    void deveImporHistoricoDeDoisCompostosSecosDistintosConformeBrSpt01() {
        CircuitProfile interlagos = circuits.requireById("interlagos-2025");
        // Apenas MEDIUM usado até agora (nenhum composto prévio diferente)
        SimulationConfig singleCompound = new SimulationConfig(
                interlagos, "teste-br-spt-01", "Teste Regra 2 Compostos",
                61, 16, 4, TireCompound.MEDIUM, 10, Set.of(),
                22.0, 4_000L, 4_000L, FlagStatus.GREEN, 0,
                interlagos.baselineServiceMillis(), 1.0, true, 1.0,
                GridLayoutProfile.CLEAN_AIR_REFERENCE
        );

        StrategyRecommendation rec = new RaceSimulationEngine(singleCompound).getSnapshot().recommendation();
        assertFalse(rec.stayOutLegal());
        assertFalse(rec.stayOutOption().legal());
        assertFalse(findOption(rec, "PIT_L62_MEDIUM").legal());
        assertTrue(findOption(rec, "PIT_L62_SOFT").legal());
        assertTrue(findOption(rec, "PIT_L62_HARD").legal());
        assertTrue(rec.bestOption().legal());
        assertNotEquals(TireCompound.MEDIUM, rec.bestOption().newCompound());
    }

    @Test
    void deveCompararRivalEmDistanciaIgualEDetectarUndercutSakhirETrafegoSuzuka() {
        RaceSimulationEngine sakhirEngine = new RaceSimulationEngine(
                scenarios.requireById(ScenarioCatalog.SAKHIR_UNDERCUT_ID).defaultConfig());
        var sakhirRec = sakhirEngine.getSnapshot().recommendation();
        assertNotNull(sakhirRec.undercutOvercut());
        assertEquals(39, sakhirRec.undercutOvercut().comparisonLap()); // 36 concluídas + 3 voltas de horizonte
        assertTrue(sakhirRec.undercutOvercut().undercutDeltaMillis() > 0L,
                "Em Sakhir com alta abrasividade, undercut deve ganhar tempo sobre o rival");

        RaceSimulationEngine suzukaEngine = new RaceSimulationEngine(
                scenarios.requireById(ScenarioCatalog.SUZUKA_TRAFFIC_BLOCK_ID).defaultConfig());
        var suzukaRec = suzukaEngine.getSnapshot().recommendation();
        assertNotNull(suzukaRec.undercutOvercut());
        assertTrue(suzukaRec.undercutOvercut().trafficCompromised(),
                "Em Suzuka com trem de tráfego atrás, retorno imediato deve sinalizar bloqueio");
        assertNotEquals(CallType.BOX_THIS_LAP, suzukaRec.callType(),
                "Motor não deve recomendar box imediato dentro do tráfego em Suzuka");
    }

    @Test
    void deveExecutarOtimizacaoCompletaDe20CarrosAbaixoDoLimiteDe100ms() {
        SimulationConfig fullRace = new SimulationConfig(
                circuits.requireById("interlagos-2025"),
                "perf", "Benchmark NFR-PERF-01",
                20, 16, 4, TireCompound.MEDIUM, 15, Set.of(TireCompound.SOFT),
                85.0, 1_100L, 1_100L, FlagStatus.GREEN, 0,
                2_400L, 0.0, false, 1.0, GridLayoutProfile.STANDARD_RACE
        );
        RaceSimulationEngine engine = new RaceSimulationEngine(fullRace);
        long startMs = System.currentTimeMillis();
        StrategyRecommendation rec = engine.changeFlag(FlagStatus.SC, 2).recommendation();
        long elapsedMs = System.currentTimeMillis() - startMs;

        assertTrue(elapsedMs < 100L, "Otimização excedeu NFR-PERF-01 (100 ms): " + elapsedMs + " ms");
        assertTrue(rec.computationTimeMicros() < 100_000L);
    }

    private StrategyOption findOption(StrategyRecommendation rec, String id) {
        return rec.allOptions().stream()
                .filter(o -> o.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Opção esperada ausente: " + id));
    }
}
