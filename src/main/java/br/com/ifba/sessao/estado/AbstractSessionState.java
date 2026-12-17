package br.com.ifba.sessao.estado;

/**
 * Provides behavior shared by concrete race-session states.
 *
 * <p>Subclasses supply their own pit-lane time loss through
 * {@link SessionState#getPitLaneLossSeconds()} and inherit the common
 * calculation in {@link #addPitLaneLossTo(double)}.</p>
 */
public abstract class AbstractSessionState implements SessionState {

    private final long pitLaneLossMillis;

    protected AbstractSessionState(long pitLaneLossMillis) {
        if (pitLaneLossMillis < 0L) {
            throw new IllegalArgumentException("A perda no pit lane não pode ser negativa.");
        }
        this.pitLaneLossMillis = pitLaneLossMillis;
    }

    @Override
    public long getPitLaneLossMillis() {
        return pitLaneLossMillis;
    }

    @Override
    public double getPitLaneLossSeconds() {
        return pitLaneLossMillis / 1000.0;
    }

    /**
     * Adds this state's pit-lane time loss to an existing strategy time.
     *
     * @param strategyTimeSeconds strategy time before adding the pit-lane loss,
     *        in seconds
     * @return strategy time including this state's estimated pit-lane loss,
     *         in seconds
     */
    public double addPitLaneLossTo(double strategyTimeSeconds) {
        return strategyTimeSeconds + getPitLaneLossSeconds();
    }
}
