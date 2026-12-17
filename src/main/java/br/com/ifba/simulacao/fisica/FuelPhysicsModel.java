package br.com.ifba.simulacao.fisica;

import br.com.ifba.sessao.estado.SessionState;

/**
 * Modelo físico de queima de combustível, efeito de massa (BR-STR-04) e reserva
 * mínima obrigatória de Parque Fechado FIA (BR-SPT-03).
 */
public final class FuelPhysicsModel {

    /** Reserva mínima obrigatória de combustível ao fim da corrida (1,0 L ≈ 0,800 kg). */
    public static final double PARC_FERME_RESERVE_KG = 0.800;

    /** Efeito padrão de massa de combustível no ritmo de volta (0,035 s por kg). */
    public static final double DEFAULT_FUEL_EFFECT_SECONDS_PER_KG = 0.035;

    private FuelPhysicsModel() {
    }

    /**
     * Calcula o consumo de combustível da volta em quilogramas de acordo com o estado da sessão.
     */
    public static double calculateLapBurnKg(double baseBurnPerLapKg, SessionState state) {
        if (baseBurnPerLapKg < 0.0) {
            throw new IllegalArgumentException("Consumo base de combustível não pode ser negativo.");
        }
        return baseBurnPerLapKg * state.getFuelBurnMultiplier();
    }

    /**
     * Calcula o ganho de tempo por volta decorrente da redução de massa queimada (BR-STR-04):
     * {@code T_fuel_delta = -δ_fuel · (M_initial - M_remaining)}.
     */
    public static double calculateMassDeltaSeconds(
            double initialFuelKg, double remainingFuelKg, long fuelEffectMillisPerKg) {
        double fuelBurnedKg = Math.max(0.0, initialFuelKg - remainingFuelKg);
        double effectSecondsPerKg = fuelEffectMillisPerKg / 1000.0;
        return -effectSecondsPerKg * fuelBurnedKg;
    }

    /**
     * Projeta o combustível restante ao cruzar a bandeira quadriculada,
     * considerando voltas restantes sob neutralização e o restante em Bandeira Verde.
     */
    public static double projectFinishFuelKg(
            double currentFuelKg,
            int remainingLaps,
            double baseBurnPerLapKg,
            int neutralizationLapsRemaining,
            SessionState currentState) {
        if (remainingLaps <= 0) {
            return currentFuelKg;
        }
        int neutralLaps = currentState.isNeutralized() && currentState.isRaceProgressing()
                ? Math.min(remainingLaps, Math.max(0, neutralizationLapsRemaining))
                : 0;
        int greenLaps = remainingLaps - neutralLaps;
        double burnNeutral = neutralLaps * baseBurnPerLapKg * currentState.getFuelBurnMultiplier();
        double burnGreen = greenLaps * baseBurnPerLapKg;
        return currentFuelKg - burnNeutral - burnGreen;
    }

    /**
     * Verifica se a projeção final viola a reserva mínima de 0,800 kg de Parque Fechado.
     */
    public static boolean isParcFermeReserveEndangered(double projectedFinishFuelKg) {
        return projectedFinishFuelKg < PARC_FERME_RESERVE_KG - 1e-9;
    }

    /**
     * Calcula quanto combustível por volta (kg/volta) precisa ser economizado via Lift & Coast
     * para encerrar a corrida acima da reserva de 0,800 kg.
     */
    public static double requiredSavingPerLapKg(double projectedFinishFuelKg, int remainingLaps) {
        if (remainingLaps <= 0 || !isParcFermeReserveEndangered(projectedFinishFuelKg)) {
            return 0.0;
        }
        return (PARC_FERME_RESERVE_KG - projectedFinishFuelKg) / remainingLaps;
    }

    /**
     * Penalidade estimada de ritmo por volta quando o piloto executa Lift & Coast
     * para cobrir o déficit de combustível (aprox. 0,45 s por 0,10 kg/volta economizado).
     */
    public static double liftAndCoastPacePenaltySeconds(double requiredSavingPerLapKg) {
        if (requiredSavingPerLapKg <= 0.0) {
            return 0.0;
        }
        return Math.min(2.5, requiredSavingPerLapKg * 4.5);
    }
}
