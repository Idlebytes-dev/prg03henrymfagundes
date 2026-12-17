package br.com.ifba.simulacao.motor;

import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.modelo.DriverProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Valida parâmetros de entrada antes de iniciar uma simulação, produzindo
 * orientações claras em português do Brasil.
 */
public final class SimulationValidator {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final Set<Integer> VALID_CAR_NUMBERS = DriverProfile.defaultGrid().stream()
            .map(DriverProfile::carNumber)
            .collect(Collectors.toUnmodifiableSet());

    private SimulationValidator() {
    }

    /**
     * Valida a configuração completa e devolve lista de erros em pt-BR (vazia se válida).
     */
    public static List<String> validate(SimulationConfig config) {
        List<String> errors = new ArrayList<>();
        if (config == null) {
            errors.add("Configuração de simulação ausente.");
            return errors;
        }
        CircuitProfile circuit = config.circuit();
        if (config.completedLaps() < 0 || config.completedLaps() >= circuit.totalLaps()) {
            errors.add(String.format(PT_BR,
                    "Volta inicial inválida: informe entre 1 e %d voltas para %s (voltas concluídas entre 0 e %d).",
                    circuit.totalLaps(), circuit.displayNameWithSeason(), circuit.totalLaps() - 1));
        }
        if (!VALID_CAR_NUMBERS.contains(config.targetCarNumber())) {
            errors.add("Piloto alvo inválido: selecione um carro presente no grid de 20 carros.");
        }
        if (!VALID_CAR_NUMBERS.contains(config.rivalCarNumber())) {
            errors.add("Piloto rival inválido: selecione um carro presente no grid de 20 carros.");
        }
        if (config.targetCarNumber() == config.rivalCarNumber()) {
            errors.add("Piloto alvo e piloto rival não podem ser o mesmo carro (#" + config.targetCarNumber() + ").");
        }
        if (config.targetTireAgeLaps() < 0 || config.targetTireAgeLaps() > 60) {
            errors.add("Idade do pneu inválida: informe um valor entre 0 e 60 voltas.");
        }
        if (config.targetTireAgeLaps() > config.completedLaps() && config.completedLaps() > 0) {
            errors.add(String.format(PT_BR,
                    "Idade do pneu (%d voltas) não pode exceder as voltas já concluídas (%d).",
                    config.targetTireAgeLaps(), config.completedLaps()));
        }
        if (!Double.isFinite(config.targetFuelKg()) || config.targetFuelKg() <= 0.0 || config.targetFuelKg() > 115.0) {
            errors.add("Combustível inicial inválido: informe entre 0,5 kg e 115,0 kg (limite máximo do tanque F1).");
        }
        if (config.targetGapToAheadMillis() < 0L || config.targetGapToAheadMillis() > 180_000L) {
            errors.add("Intervalo para o carro à frente inválido: informe entre 0,0 s e 180,0 s.");
        }
        if (Math.abs(config.rivalGapToTargetMillis()) > 180_000L) {
            errors.add("Diferença para o rival inválida: informe entre -180,0 s e +180,0 s.");
        }
        if (config.customServiceMillis() < 1_500L || config.customServiceMillis() > 15_000L) {
            errors.add("Tempo estacionário de troca de pneus inválido: informe entre 1,5 s e 15,0 s.");
        }
        if (circuit.greenPitLossMillis() < 8_000L || circuit.greenPitLossMillis() > 45_000L) {
            errors.add("Perda de pit em Bandeira Verde fora da faixa física (8,0 s a 45,0 s).");
        }
        if (circuit.vscPitLossMillis() <= 0L || circuit.vscPitLossMillis() > circuit.greenPitLossMillis()) {
            errors.add("Perda de pit em VSC deve ser positiva e menor ou igual à perda em Bandeira Verde.");
        }
        if (circuit.scPitLossMillis() <= 0L || circuit.scPitLossMillis() > circuit.greenPitLossMillis()) {
            errors.add("Perda de pit em Safety Car deve ser positiva e menor ou igual à perda em Bandeira Verde.");
        }
        if (config.initialNeutralizationLaps() < 0 || config.initialNeutralizationLaps() > 15) {
            errors.add("Duração restante de neutralização (SC/VSC) deve estar entre 0 e 15 voltas.");
        }
        if (config.wearMultiplierOverride() < 0.0 || config.wearMultiplierOverride() > 3.0) {
            errors.add("Fator de desgaste deve estar entre 0,0 (padrão do circuito) e 3,0.");
        }
        if (config.playbackSpeedMultiplier() <= 0.0 || config.playbackSpeedMultiplier() > 16.0) {
            errors.add("Velocidade de reprodução inválida.");
        }
        return errors;
    }

    public static void requireValid(SimulationConfig config) {
        List<String> errors = validate(config);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join("\n", errors));
        }
    }
}
