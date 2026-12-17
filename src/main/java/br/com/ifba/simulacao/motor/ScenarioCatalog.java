package br.com.ifba.simulacao.motor;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.motor.SimulationConfig.GridLayoutProfile;
import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Catálogo de cenários reproduzíveis cobrindo todos os dilemas estratégicos da Fórmula 1.
 */
public final class ScenarioCatalog {

    public static final String INTERLAGOS_SC_REFERENCE_ID = "interlagos-sc-referencia";
    public static final String INTERLAGOS_YOUNG_TIRES_ID = "interlagos-pneus-jovens";
    public static final String MARINA_BAY_SC_LONG_PIT_ID = "marina-bay-pit-longo";
    public static final String SAKHIR_UNDERCUT_ID = "sakhir-undercut-rival";
    public static final String SUZUKA_TRAFFIC_BLOCK_ID = "suzuka-trafego-retorno";
    public static final String SILVERSTONE_CLIFF_FUEL_ID = "silverstone-cliff-combustivel";

    private final List<ScenarioPreset> presets;

    public ScenarioCatalog(CircuitCatalog circuitCatalog) {
        Objects.requireNonNull(circuitCatalog, "circuitCatalog é obrigatório");
        CircuitProfile interlagos = circuitCatalog.requireById("interlagos-2025");
        CircuitProfile marinaBay = circuitCatalog.requireById("marina-bay-2025");
        CircuitProfile sakhir = circuitCatalog.requireById("sakhir-2025");
        CircuitProfile suzuka = circuitCatalog.requireById("suzuka-2026");
        CircuitProfile silverstone = circuitCatalog.requireById("silverstone-2026");

        this.presets = List.of(
                new ScenarioPreset(
                        INTERLAGOS_SC_REFERENCE_ID,
                        "Interlagos — Oportunidade de Safety Car (Demo Principal)",
                        "DEMO PRINCIPAL",
                        "10 voltas finais (V62/71), Duro prévio + Médio com 17 voltas em ar limpo. "
                                + "Inicia em Bandeira Verde para demonstrar a virada ao acionar o Safety Car.",
                        "Verde: ficar na pista vence por 5,246 s • Safety Car: Box → Macio ganha +4,176 s.",
                        new SimulationConfig(
                                interlagos,
                                INTERLAGOS_SC_REFERENCE_ID,
                                "Interlagos — Oportunidade de Safety Car",
                                61, 16, 4,
                                TireCompound.MEDIUM, 17, Set.of(TireCompound.HARD),
                                22.0, 4_200L, 4_200L,
                                FlagStatus.GREEN, 0,
                                interlagos.baselineServiceMillis(),
                                1.0, true, 1.0,
                                GridLayoutProfile.CLEAN_AIR_REFERENCE
                        )
                ),
                new ScenarioPreset(
                        INTERLAGOS_YOUNG_TIRES_ID,
                        "Interlagos — Pneus Jovens sob Safety Car (Contraexemplo)",
                        "CONTRAEXEMPLO",
                        "Mesmas 10 voltas finais em Interlagos sob Safety Car, mas com Médio de apenas 12 voltas.",
                        "Ganho de pneu cai para 10,384 s < 11,378 s de pit SC → Ficar na pista vence por 0,994 s.",
                        new SimulationConfig(
                                interlagos,
                                INTERLAGOS_YOUNG_TIRES_ID,
                                "Interlagos — Pneus Jovens (Contraexemplo SC)",
                                61, 16, 4,
                                TireCompound.MEDIUM, 12, Set.of(TireCompound.HARD),
                                22.0, 4_200L, 4_200L,
                                FlagStatus.SC, 0,
                                interlagos.baselineServiceMillis(),
                                1.0, true, 1.0,
                                GridLayoutProfile.CLEAN_AIR_REFERENCE
                        )
                ),
                new ScenarioPreset(
                        MARINA_BAY_SC_LONG_PIT_ID,
                        "Marina Bay — Pit Lane Longo sob Safety Car",
                        "CALIBRAÇÃO DE PISTA",
                        "Mesmo cenário de 10 voltas finais e Médio de 17 voltas sob Safety Car, agora em Singapura.",
                        "Com pit SC de 15,918 s contra 15,554 s de ganho de pneu, ficar na pista vence por 0,364 s.",
                        new SimulationConfig(
                                marinaBay,
                                MARINA_BAY_SC_LONG_PIT_ID,
                                "Marina Bay — Pit Lane Longo sob SC",
                                52, 16, 4,
                                TireCompound.MEDIUM, 17, Set.of(TireCompound.HARD),
                                22.0, 4_200L, 4_200L,
                                FlagStatus.SC, 0,
                                marinaBay.baselineServiceMillis(),
                                1.0, true, 1.0,
                                GridLayoutProfile.CLEAN_AIR_REFERENCE
                        )
                ),
                new ScenarioPreset(
                        SAKHIR_UNDERCUT_ID,
                        "Sakhir — Batalha de Undercut pelo Pódio",
                        "UNDERCUT",
                        "Volta 37/57 no Bahrein (alta abrasividade 1,30). LEC em P3 a 1,35 s de NOR em P2, "
                                + "ambos com pneus gastos e janela limpa atrás.",
                        "Pneus novos em asfalto abrasivo geram undercut imediato contra o rival à frente.",
                        new SimulationConfig(
                                sakhir,
                                SAKHIR_UNDERCUT_ID,
                                "Sakhir — Batalha de Undercut",
                                36, 16, 4,
                                TireCompound.MEDIUM, 20, Set.of(TireCompound.SOFT),
                                41.5, 1_350L, 1_350L,
                                FlagStatus.GREEN, 0,
                                sakhir.baselineServiceMillis(),
                                0.0, false, 1.0,
                                GridLayoutProfile.UNDERCUT_BATTLE
                        )
                ),
                new ScenarioPreset(
                        SUZUKA_TRAFFIC_BLOCK_ID,
                        "Suzuka — Retorno Bloqueado por Tráfego (Overcut)",
                        "TRÁFEGO / OVERCUT",
                        "Volta 33/53 no Japão. NOR em P3 rodando em ar limpo, mas um trem de carros lentos "
                                + "ocupa exatamente a janela de retorno de 23,75 s atrás.",
                        "Motor detecta bloqueio em ar sujo (< 0,8 s) e favorece estender o stint / overcut.",
                        new SimulationConfig(
                                suzuka,
                                SUZUKA_TRAFFIC_BLOCK_ID,
                                "Suzuka — Retorno Bloqueado por Tráfego",
                                32, 4, 1,
                                TireCompound.MEDIUM, 14, Set.of(TireCompound.HARD),
                                43.0, 3_400L, 3_400L,
                                FlagStatus.GREEN, 0,
                                suzuka.baselineServiceMillis(),
                                0.0, false, 1.0,
                                GridLayoutProfile.TRAFFIC_TRAIN_BEHIND
                        )
                ),
                new ScenarioPreset(
                        SILVERSTONE_CLIFF_FUEL_ID,
                        "Silverstone — Cliff Térmico e Alerta de Combustível",
                        "CLIFF + COMBUSTÍVEL",
                        "Volta 39/52 na Grã-Bretanha. HAM com Macio de 19 voltas (acima do cliff de 18 v), "
                                + "apenas 1 composto usado e combustível próximo ao limite de 0,800 kg.",
                        "Dispara alarmes BR-STR-03 (Cliff), BR-SPT-03 (Parque Fechado) e BR-SPT-01 (2º composto).",
                        new SimulationConfig(
                                silverstone,
                                SILVERSTONE_CLIFF_FUEL_ID,
                                "Silverstone — Cliff e Combustível Crítico",
                                38, 44, 63,
                                TireCompound.SOFT, 19, Set.of(),
                                26.60, 2_100L, 2_100L,
                                FlagStatus.GREEN, 0,
                                silverstone.baselineServiceMillis(),
                                0.0, false, 1.0,
                                GridLayoutProfile.LATE_STINT_PRESSURE
                        )
                )
        );
    }

    public List<ScenarioPreset> listAll() {
        return presets;
    }

    public ScenarioPreset defaultPreset() {
        return requireById(INTERLAGOS_SC_REFERENCE_ID);
    }

    public ScenarioPreset requireById(String id) {
        return presets.stream()
                .filter(p -> p.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Cenário não encontrado: " + id));
    }
}
