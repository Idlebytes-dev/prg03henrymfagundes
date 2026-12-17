package br.com.ifba.simulacao.fisica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Utilitário de precisão em milissegundos inteiros (half-up) e formatação pt-BR.
 */
public final class PrecisionMillis {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private PrecisionMillis() {
    }

    /**
     * Converte segundos em ponto flutuante para milissegundos inteiros com
     * arredondamento simétrico half-up.
     */
    public static long secondsToMillisHalfUp(double seconds) {
        if (!Double.isFinite(seconds)) {
            throw new IllegalArgumentException("Tempo em segundos inválido: " + seconds);
        }
        return BigDecimal.valueOf(seconds)
                .movePointRight(3)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    /** Formata um delta em segundos com sinal e 3 casas decimais (ex.: +4,176 s ou -5,246 s). */
    public static String formatSignedSeconds3(long millis) {
        String sign = millis > 0 ? "+" : (millis < 0 ? "-" : "");
        long abs = Math.abs(millis);
        return String.format(PT_BR, "%s%.3f s", sign, abs / 1000.0);
    }

    /** Formata um valor em segundos com 1 casa decimal para exibição de aproximações (ex.: 11,4 s). */
    public static String formatApproxSeconds1(long millis) {
        return String.format(PT_BR, "%.1f s", millis / 1000.0);
    }

    /** Formata um valor em segundos com 3 casas decimais (ex.: 20,800 s). */
    public static String formatExactSeconds3(long millis) {
        return String.format(PT_BR, "%.3f s", millis / 1000.0);
    }

    /** Formata tempo de volta no padrão mm:ss,SSS (ex.: 1:12,485). */
    public static String formatLapTime(long lapTimeMillis) {
        if (lapTimeMillis <= 0L) {
            return "--:--,---";
        }
        long minutes = lapTimeMillis / 60_000L;
        long remMillis = lapTimeMillis % 60_000L;
        long seconds = remMillis / 1_000L;
        long ms = remMillis % 1_000L;
        return String.format(PT_BR, "%d:%02d,%03d", minutes, seconds, ms);
    }

    /** Formata intervalo/gap para a torre de tempos (ex.: +1,420 s ou LÍDER). */
    public static String formatGap(long gapMillis) {
        if (gapMillis <= 0L) {
            return "LÍDER";
        }
        return String.format(PT_BR, "+%.3f s", gapMillis / 1000.0);
    }
}
