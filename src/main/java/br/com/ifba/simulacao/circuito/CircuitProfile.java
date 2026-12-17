package br.com.ifba.simulacao.circuito;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.sessao.estado.GreenFlagState;
import br.com.ifba.sessao.estado.RedFlagState;
import br.com.ifba.sessao.estado.SafetyCarState;
import br.com.ifba.sessao.estado.SessionState;
import br.com.ifba.sessao.estado.VirtualSafetyCarState;
import java.util.Objects;

/**
 * Perfil imutável e calibrado por temporada de um circuito de Fórmula 1.
 *
 * <p>As perdas de pit lane já incluem o tempo padrão de troca estacionária
 * ({@code baselineServiceMillis}). Quando um tempo de serviço personalizado é
 * informado, apenas a diferença em relação ao baseline é aplicada — evitando
 * dupla contagem do serviço.</p>
 */
public record CircuitProfile(
        String id,
        String name,
        String officialCircuitName,
        String country,
        int season,
        int totalLaps,
        int lapDistanceMeters,
        long baseLapTimeMillis,
        long greenPitLossMillis,
        long vscPitLossMillis,
        long scPitLossMillis,
        long baselineServiceMillis,
        double abrasivenessFactor,
        double trackTempCelsius,
        long dirtyAirPenaltyMillis,
        long overtakingDeltaMillis,
        int drsZonesCount,
        long drsGainMillis,
        double baseFuelBurnPerLapKg,
        long fuelEffectMillisPerKg,
        ValueProvenance greenProvenance,
        ValueProvenance vscProvenance,
        ValueProvenance scProvenance,
        String greenSourceNote,
        String neutralizedSourceNote,
        String eventUrl
) {
    /** Multiplicador agrupado OpenF1 (DataField cap. 14) para Virtual Safety Car. */
    public static final int VSC_POOLED_RATIO_MILLIS = 645;
    /** Multiplicador agrupado OpenF1 (DataField cap. 14) para Safety Car físico. */
    public static final int SC_POOLED_RATIO_MILLIS = 547;

    public CircuitProfile {
        Objects.requireNonNull(id, "id do circuito é obrigatório");
        Objects.requireNonNull(name, "nome do circuito é obrigatório");
        Objects.requireNonNull(officialCircuitName, "nome oficial do circuito é obrigatório");
        Objects.requireNonNull(country, "país do circuito é obrigatório");
        Objects.requireNonNull(greenProvenance, "proveniência da bandeira verde é obrigatória");
        Objects.requireNonNull(vscProvenance, "proveniência de VSC é obrigatória");
        Objects.requireNonNull(scProvenance, "proveniência de SC é obrigatória");
        Objects.requireNonNull(greenSourceNote, "nota de fonte da bandeira verde é obrigatória");
        Objects.requireNonNull(neutralizedSourceNote, "nota de fonte neutralizada é obrigatória");
        Objects.requireNonNull(eventUrl, "URL de referência do evento é obrigatória");
        if (totalLaps < 1) {
            throw new IllegalArgumentException("Número total de voltas deve ser positivo.");
        }
        if (lapDistanceMeters < 500) {
            throw new IllegalArgumentException("Extensão da volta inválida.");
        }
        if (baseLapTimeMillis <= 0L) {
            throw new IllegalArgumentException("Tempo base de volta deve ser positivo.");
        }
        if (greenPitLossMillis <= 0L || vscPitLossMillis <= 0L || scPitLossMillis <= 0L) {
            throw new IllegalArgumentException("Perdas de pit lane devem ser positivas.");
        }
        if (baselineServiceMillis < 0L) {
            throw new IllegalArgumentException("Tempo base de serviço não pode ser negativo.");
        }
        if (abrasivenessFactor <= 0.0) {
            throw new IllegalArgumentException("Fator de abrasividade deve ser positivo.");
        }
        if (baseFuelBurnPerLapKg <= 0.0) {
            throw new IllegalArgumentException("Consumo base de combustível deve ser positivo.");
        }
    }

    /**
     * Aplica razão agrupada com arredondamento half-up em milissegundos inteiros.
     */
    public static long applyPooledRatioMillis(long greenMillis, int ratioMilli) {
        return (greenMillis * ratioMilli + 500L) / 1000L;
    }

    public String displayNameWithSeason() {
        return name + " " + season;
    }

    public double raceDistanceKm() {
        return (totalLaps * (double) lapDistanceMeters) / 1000.0;
    }

    public double lapDistanceKm() {
        return lapDistanceMeters / 1000.0;
    }

    /**
     * Calcula o custo de pit lane efetivo para a bandeira dada, somando apenas
     * o delta do tempo de serviço em relação ao baseline incluso.
     */
    public long effectivePitLossMillis(FlagStatus flag, long customServiceMillis) {
        long serviceDelta = customServiceMillis - baselineServiceMillis;
        return switch (flag) {
            case GREEN -> Math.max(1_000L, greenPitLossMillis + serviceDelta);
            case VSC -> Math.max(1_000L, vscPitLossMillis + serviceDelta);
            case SC -> Math.max(1_000L, scPitLossMillis + serviceDelta);
            case RED -> 0L;
        };
    }

    public long effectivePitLossMillis(FlagStatus flag) {
        return effectivePitLossMillis(flag, baselineServiceMillis);
    }

    /** Economia estimada de uma parada sob VSC comparada à Bandeira Verde. */
    public long vscSavingVsGreenMillis() {
        return greenPitLossMillis - vscPitLossMillis;
    }

    /** Economia estimada de uma parada sob Safety Car comparada à Bandeira Verde. */
    public long scSavingVsGreenMillis() {
        return greenPitLossMillis - scPitLossMillis;
    }

    /** Economia estimada para uma bandeira qualquer comparada à Bandeira Verde. */
    public long savingVsGreenMillis(FlagStatus flag, long customServiceMillis) {
        if (flag == FlagStatus.GREEN || flag == FlagStatus.RED) {
            return 0L;
        }
        return effectivePitLossMillis(FlagStatus.GREEN, customServiceMillis)
                - effectivePitLossMillis(flag, customServiceMillis);
    }

    /**
     * Instancia o {@link SessionState} concreto calibrado para este circuito.
     */
    public SessionState createSessionState(FlagStatus flag, long customServiceMillis) {
        Objects.requireNonNull(flag, "flag é obrigatória");
        long pitLoss = effectivePitLossMillis(flag, customServiceMillis);
        return switch (flag) {
            case GREEN -> new GreenFlagState(pitLoss);
            case VSC -> new VirtualSafetyCarState(pitLoss);
            case SC -> new SafetyCarState(pitLoss);
            case RED -> new RedFlagState(0L);
        };
    }

    public SessionState createSessionState(FlagStatus flag) {
        return createSessionState(flag, baselineServiceMillis);
    }

    /**
     * Retorna uma cópia do perfil com valores customizados de perda no pit lane.
     */
    public CircuitProfile withCustomPitLosses(long newGreenMillis, long newVscMillis, long newScMillis) {
        ValueProvenance newGreenProv = newGreenMillis == greenPitLossMillis
                ? greenProvenance : ValueProvenance.USER_CUSTOM;
        ValueProvenance newVscProv = newVscMillis == vscPitLossMillis
                ? vscProvenance : ValueProvenance.USER_CUSTOM;
        ValueProvenance newScProv = newScMillis == scPitLossMillis
                ? scProvenance : ValueProvenance.USER_CUSTOM;
        return new CircuitProfile(
                id, name, officialCircuitName, country, season,
                totalLaps, lapDistanceMeters, baseLapTimeMillis,
                newGreenMillis, newVscMillis, newScMillis, baselineServiceMillis,
                abrasivenessFactor, trackTempCelsius, dirtyAirPenaltyMillis,
                overtakingDeltaMillis, drsZonesCount, drsGainMillis,
                baseFuelBurnPerLapKg, fuelEffectMillisPerKg,
                newGreenProv, newVscProv, newScProv,
                greenSourceNote, neutralizedSourceNote, eventUrl
        );
    }
}
