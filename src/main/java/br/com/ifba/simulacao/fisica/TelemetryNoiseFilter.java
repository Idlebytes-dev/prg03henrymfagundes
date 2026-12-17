package br.com.ifba.simulacao.fisica;

import java.util.Arrays;

/**
 * Filtro de mediana móvel (N = 5) e validação de envelope físico de velocidade (BR-TEL-01).
 *
 * <p>Usa arrays primitivos pré-alocados para evitar churn no heap durante ingestão contínua.</p>
 */
public final class TelemetryNoiseFilter {

    public static final int WINDOW_SIZE = 5;
    public static final double MIN_SPEED_KPH = 0.0;
    public static final double MAX_SPEED_KPH = 420.0;
    public static final double MAX_ACCEL_DELTA_KPH = 65.0;

    private final double[] ring = new double[WINDOW_SIZE];
    private final double[] scratch = new double[WINDOW_SIZE];
    private int count;
    private int cursor;
    private double lastMedian = Double.NaN;

    /**
     * Valida e incorpora uma amostra de velocidade, descartando picos impossíveis.
     *
     * @param rawSpeedKph amostra bruta em km/h
     * @return velocidade filtrada pela mediana móvel
     */
    public double ingestSpeed(double rawSpeedKph) {
        boolean inEnvelope = Double.isFinite(rawSpeedKph)
                && rawSpeedKph >= MIN_SPEED_KPH
                && rawSpeedKph <= MAX_SPEED_KPH;
        boolean accelValid = Double.isNaN(lastMedian)
                || Math.abs(rawSpeedKph - lastMedian) <= MAX_ACCEL_DELTA_KPH;

        if (!inEnvelope || !accelValid) {
            return Double.isNaN(lastMedian) ? 0.0 : lastMedian;
        }

        ring[cursor] = rawSpeedKph;
        cursor = (cursor + 1) % WINDOW_SIZE;
        if (count < WINDOW_SIZE) {
            count++;
        }

        System.arraycopy(ring, 0, scratch, 0, count);
        Arrays.sort(scratch, 0, count);
        lastMedian = scratch[count / 2];
        return lastMedian;
    }

    public void reset() {
        Arrays.fill(ring, 0.0);
        count = 0;
        cursor = 0;
        lastMedian = Double.NaN;
    }
}
