package br.com.ifba.simulacao.fisica;

import br.com.ifba.sessao.estado.GreenFlagState;
import br.com.ifba.sessao.estado.RedFlagState;
import br.com.ifba.sessao.estado.SafetyCarState;
import br.com.ifba.sessao.estado.VirtualSafetyCarState;
import br.com.ifba.simulacao.pneu.TireCompound;
import br.com.ifba.simulacao.pneu.TireDegradationStrategy;
import br.com.ifba.simulacao.pneu.TireStrategyFactory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MotorsportPhysicsTest {

    @Test
    void deveReproduzirExatamenteEquacoesDeDesgasteDeReferenciaEmArLimpo() {
        TireDegradationStrategy medium = TireStrategyFactory.forCompound(TireCompound.MEDIUM);
        TireDegradationStrategy soft = TireStrategyFactory.forCompound(TireCompound.SOFT);

        // Médio com 17 voltas por 10 voltas (idades 17..26) = 15,994 s exatos
        double oldMedium17 = 0.0;
        for (int age = 17; age <= 26; age++) {
            oldMedium17 += medium.calculateLapDeltaSeconds(age, 1.0, false);
        }
        assertEquals(15_994L, PrecisionMillis.secondsToMillisHalfUp(oldMedium17));

        // Macio novo por 10 voltas (idades 0..9) + offset -0,400/volta + aquecimento 0,600 s = 0,440 s exatos
        double freshSoft = 0.0;
        for (int age = 0; age <= 9; age++) {
            freshSoft += soft.calculateLapDeltaSeconds(age, 1.0, age == 0);
        }
        assertEquals(440L, PrecisionMillis.secondsToMillisHalfUp(freshSoft));
        assertEquals(15_554L, PrecisionMillis.secondsToMillisHalfUp(oldMedium17 - freshSoft));

        // Médio com 12 voltas por 10 voltas (idades 12..21) = 10,824 s -> ganho vs Macio novo = 10,384 s
        double medium12 = 0.0;
        for (int age = 12; age <= 21; age++) {
            medium12 += medium.calculateLapDeltaSeconds(age, 1.0, false);
        }
        assertEquals(10_824L, PrecisionMillis.secondsToMillisHalfUp(medium12));
        assertEquals(10_384L, PrecisionMillis.secondsToMillisHalfUp(medium12 - freshSoft));
    }

    @Test
    void deveAplicarCliffExponencialExatamenteNosLimiaresDeCadaComposto() {
        TireDegradationStrategy soft = TireStrategyFactory.forCompound(TireCompound.SOFT);
        TireDegradationStrategy medium = TireStrategyFactory.forCompound(TireCompound.MEDIUM);
        TireDegradationStrategy hard = TireStrategyFactory.forCompound(TireCompound.HARD);

        assertFalse(soft.isAtOrPastCliff(17));
        assertTrue(soft.isAtOrPastCliff(18));
        double softAt17 = soft.calculateLapDegradationSeconds(17, 1.0);
        double softAt18 = soft.calculateLapDegradationSeconds(18, 1.0);
        assertTrue(softAt18 - softAt17 > 0.60, "Salto no cliff do Macio deve ser acentuado");

        assertFalse(medium.isAtOrPastCliff(27));
        assertTrue(medium.isAtOrPastCliff(28));

        assertFalse(hard.isAtOrPastCliff(41));
        assertTrue(hard.isAtOrPastCliff(42));
    }

    @Test
    void deveValidarReservaMinimaDeCombustivelParqueFechadoEQueimaPorBandeira() {
        assertEquals(-3.500, FuelPhysicsModel.calculateMassDeltaSeconds(100.0, 0.0, 35L), 0.0001);
        assertEquals(1.60, FuelPhysicsModel.calculateLapBurnKg(1.60, new GreenFlagState()), 0.0001);
        assertEquals(1.04, FuelPhysicsModel.calculateLapBurnKg(1.60, new VirtualSafetyCarState()), 0.0001);
        assertEquals(0.80, FuelPhysicsModel.calculateLapBurnKg(1.60, new SafetyCarState()), 0.0001);
        assertEquals(0.00, FuelPhysicsModel.calculateLapBurnKg(1.60, new RedFlagState()), 0.0001);

        // Fronteira exata da reserva de 0,800 kg (BR-SPT-03)
        assertFalse(FuelPhysicsModel.isParcFermeReserveEndangered(0.800));
        assertTrue(FuelPhysicsModel.isParcFermeReserveEndangered(0.799));
        assertTrue(FuelPhysicsModel.requiredSavingPerLapKg(0.400, 10) > 0.039);
        assertEquals(0.0, FuelPhysicsModel.requiredSavingPerLapKg(0.900, 10), 0.0001);
    }

    @Test
    void deveRespeitarLimiaresDeArSujoDrsETrafegoSevero() {
        // Ar limpo acima de 1,200 s
        assertFalse(WakePhysicsModel.isInDirtyAir(1_201L));
        assertEquals(1.0, WakePhysicsModel.calculateThermalWearMultiplier(1_201L), 0.0001);
        assertEquals(0.0, WakePhysicsModel.calculateAeroLossSeconds(1_201L, 350L), 0.0001);

        // Dentro de ar sujo (<= 1,200 s)
        assertTrue(WakePhysicsModel.isInDirtyAir(1_200L));
        assertTrue(WakePhysicsModel.isInDirtyAir(600L));
        assertEquals(1.15, WakePhysicsModel.calculateThermalWearMultiplier(600L), 0.0001);
        assertEquals(0.175, WakePhysicsModel.calculateAeroLossSeconds(600L, 350L), 0.0001);

        // Limiar DRS <= 1,000 s somente em Bandeira Verde e após volta 2
        assertTrue(WakePhysicsModel.isDrsEligible(1_000L, true, 5));
        assertFalse(WakePhysicsModel.isDrsEligible(1_001L, true, 5));
        assertFalse(WakePhysicsModel.isDrsEligible(800L, false, 5));
        assertFalse(WakePhysicsModel.isDrsEligible(800L, true, 1));

        // Bloqueio severo <= 0,800 s
        assertTrue(WakePhysicsModel.isSeverelyBlocked(800L));
        assertFalse(WakePhysicsModel.isSeverelyBlocked(801L));
    }

    @Test
    void deveDescartarPicosFisicamenteImpossiveisNoFiltroDeMedianaMovel() {
        TelemetryNoiseFilter filter = new TelemetryNoiseFilter();
        assertEquals(310.0, filter.ingestSpeed(310.0), 0.01);
        assertEquals(312.0, filter.ingestSpeed(312.0), 0.01);
        assertEquals(312.0, filter.ingestSpeed(315.0), 0.01);
        // Pico impossível de 800 km/h descartado preservando a mediana válida
        assertEquals(312.0, filter.ingestSpeed(800.0), 0.01);
        assertEquals(312.0, filter.ingestSpeed(-20.0), 0.01);
    }
}
