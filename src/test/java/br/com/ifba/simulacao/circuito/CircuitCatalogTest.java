package br.com.ifba.simulacao.circuito;

import br.com.ifba.sessao.entity.Session;
import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.sessao.estado.GreenFlagState;
import br.com.ifba.sessao.estado.SafetyCarState;
import br.com.ifba.sessao.estado.VirtualSafetyCarState;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class CircuitCatalogTest {

    @Test
    void deveCarregarCincoCircuitosComPerdasCalibradasEEconomiasExatas() {
        CircuitCatalog catalog = CircuitCatalog.loadDefault();
        assertEquals(5, catalog.listAll().size());

        CircuitProfile interlagos = catalog.requireById("interlagos-2025");
        assertEquals(71, interlagos.totalLaps());
        assertEquals(20_800L, interlagos.greenPitLossMillis());
        assertEquals(13_416L, interlagos.vscPitLossMillis());
        assertEquals(11_378L, interlagos.scPitLossMillis());
        assertEquals(9_422L, interlagos.scSavingVsGreenMillis());
        assertEquals(ValueProvenance.MEASURED_F1_BRIEFING, interlagos.greenProvenance());
        assertEquals(ValueProvenance.ESTIMATED_POOLED_RATIO, interlagos.vscProvenance());
        assertEquals(ValueProvenance.ESTIMATED_POOLED_RATIO, interlagos.scProvenance());

        CircuitProfile silverstone = catalog.requireById("silverstone-2026");
        assertEquals(52, silverstone.totalLaps());
        assertEquals(20_000L, silverstone.greenPitLossMillis());
        assertEquals(12_900L, silverstone.vscPitLossMillis());
        assertEquals(10_940L, silverstone.scPitLossMillis());
        assertEquals(9_060L, silverstone.scSavingVsGreenMillis());

        CircuitProfile sakhir = catalog.requireById("sakhir-2025");
        assertEquals(57, sakhir.totalLaps());
        assertEquals(22_900L, sakhir.greenPitLossMillis());
        assertEquals(14_771L, sakhir.vscPitLossMillis());
        assertEquals(12_526L, sakhir.scPitLossMillis());
        assertEquals(10_374L, sakhir.scSavingVsGreenMillis());

        CircuitProfile suzuka = catalog.requireById("suzuka-2026");
        assertEquals(53, suzuka.totalLaps());
        assertEquals(23_750L, suzuka.greenPitLossMillis());
        assertEquals(15_319L, suzuka.vscPitLossMillis());
        assertEquals(11_750L, suzuka.scPitLossMillis());
        assertEquals(12_000L, suzuka.scSavingVsGreenMillis());
        assertEquals(ValueProvenance.ESTIMATED_POOLED_RATIO, suzuka.vscProvenance());
        assertEquals(ValueProvenance.DEBRIEF_OVERRIDE, suzuka.scProvenance());

        CircuitProfile marinaBay = catalog.requireById("marina-bay-2025");
        assertEquals(62, marinaBay.totalLaps());
        assertEquals(29_100L, marinaBay.greenPitLossMillis());
        assertEquals(18_770L, marinaBay.vscPitLossMillis());
        assertEquals(15_918L, marinaBay.scPitLossMillis());
        assertEquals(13_182L, marinaBay.scSavingVsGreenMillis());
    }

    @Test
    void deveContarServicoApenasUmaVezUsandoDiferencaSobreBaseline() {
        CircuitProfile interlagos = CircuitCatalog.loadDefault().requireById("interlagos-2025");
        // Baseline de serviço (2,4 s) já está incluído em 20,800 s
        assertEquals(20_800L, interlagos.effectivePitLossMillis(FlagStatus.GREEN, 2_400L));
        // Troca lenta (+1,1 s acima do baseline) soma apenas +1100 ms
        assertEquals(21_900L, interlagos.effectivePitLossMillis(FlagStatus.GREEN, 3_500L));
        assertEquals(12_478L, interlagos.effectivePitLossMillis(FlagStatus.SC, 3_500L));
        // Troca rápida (-0,4 s abaixo do baseline) reduz apenas 400 ms
        assertEquals(20_400L, interlagos.effectivePitLossMillis(FlagStatus.GREEN, 2_000L));
    }

    @Test
    void deveSuportarSobrescritaExternaDeCircuitoSemEditarCodigoDoMotor(@TempDir Path tempDir) throws Exception {
        Path overrideFile = tempDir.resolve("circuitos.properties");
        Files.writeString(overrideFile, """
                circuit.interlagos-2025.greenPitLossMillis=21200
                circuit.interlagos-2025.scPitLossMillis=10500
                circuit.interlagos-2025.scProvenance=USER_CUSTOM
                """);

        CircuitCatalog catalog = CircuitCatalog.load(CircuitCatalog.DEFAULT_RESOURCE, overrideFile);
        CircuitProfile interlagos = catalog.requireById("interlagos-2025");

        assertEquals(21_200L, interlagos.greenPitLossMillis());
        assertEquals(13_674L, interlagos.vscPitLossMillis()); // auto recalculado (21200 * 0.645)
        assertEquals(10_500L, interlagos.scPitLossMillis());
        assertEquals(ValueProvenance.USER_CUSTOM, interlagos.scProvenance());
    }

    @Test
    void devePreservarDefaultsLegadosEUsarCircuitoSelecionadoEmNovasSessoes() {
        // Legado intacto: 21.5 / 12.0 / 12.0
        assertEquals(21.5, new GreenFlagState().getPitLaneLossSeconds(), 0.001);
        assertEquals(12.0, new VirtualSafetyCarState().getPitLaneLossSeconds(), 0.001);
        assertEquals(12.0, new SafetyCarState().getPitLaneLossSeconds(), 0.001);

        // Nova sessão calibrada por circuito sempre usa dados do circuito selecionado
        CircuitProfile marinaBay = CircuitCatalog.loadDefault().requireById("marina-bay-2025");
        Session session = new Session(marinaBay, FlagStatus.GREEN);
        assertEquals(29.100, session.getPitLaneLossSeconds(), 0.0001);

        session.transitionTo(FlagStatus.VSC);
        assertEquals(18.770, session.getPitLaneLossSeconds(), 0.0001);

        session.transitionTo(FlagStatus.SC);
        assertEquals(15.918, session.getPitLaneLossSeconds(), 0.0001);

        session.transitionTo(FlagStatus.RED);
        assertEquals(0.0, session.getPitLaneLossSeconds(), 0.0001);
        assertFalse(session.getCurrentState().isRaceProgressing());
    }
}
