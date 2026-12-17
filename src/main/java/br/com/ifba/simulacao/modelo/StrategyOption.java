package br.com.ifba.simulacao.modelo;

import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.Arrays;
import java.util.Objects;

/**
 * Uma opção estratégica avaliada pelo otimizador até a mesma volta final da corrida.
 *
 * <p>Convenção de sinal para {@code deltaVsStayOutMillis}: valores positivos
 * representam GANHO líquido em relação a ficar na pista (terminar mais rápido);
 * valores negativos representam PERDA líquida.</p>
 */
public record StrategyOption(
        String id,
        String labelPtBr,
        boolean stayOut,
        int pitLap,
        TireCompound newCompound,
        boolean legal,
        String illegalityReasonPtBr,
        long projectedFinishTimeMillis,
        long deltaVsStayOutMillis,
        long deltaVsBestMillis,
        long tirePaceGainMillis,
        long pitLossCostMillis,
        long trafficLossMillis,
        int projectedRejoinPosition,
        String rejoinCarAheadCode,
        long rejoinGapAheadMillis,
        boolean rejoinInTraffic,
        boolean cliffRisk,
        long[] cumulativeGainByLapMillis
) {
    public StrategyOption {
        Objects.requireNonNull(id, "id é obrigatório");
        Objects.requireNonNull(labelPtBr, "labelPtBr é obrigatório");
        cumulativeGainByLapMillis = cumulativeGainByLapMillis == null
                ? new long[0]
                : Arrays.copyOf(cumulativeGainByLapMillis, cumulativeGainByLapMillis.length);
    }

    @Override
    public long[] cumulativeGainByLapMillis() {
        return Arrays.copyOf(cumulativeGainByLapMillis, cumulativeGainByLapMillis.length);
    }

    public StrategyOption withDeltaVsBest(long bestFinishMillis) {
        long diff = legal && bestFinishMillis < Long.MAX_VALUE
                ? projectedFinishTimeMillis - bestFinishMillis
                : Long.MAX_VALUE;
        return new StrategyOption(
                id, labelPtBr, stayOut, pitLap, newCompound, legal, illegalityReasonPtBr,
                projectedFinishTimeMillis, deltaVsStayOutMillis, diff,
                tirePaceGainMillis, pitLossCostMillis, trafficLossMillis,
                projectedRejoinPosition, rejoinCarAheadCode, rejoinGapAheadMillis,
                rejoinInTraffic, cliffRisk, cumulativeGainByLapMillis
        );
    }
}
