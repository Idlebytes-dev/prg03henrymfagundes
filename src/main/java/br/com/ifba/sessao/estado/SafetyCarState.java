package br.com.ifba.sessao.estado;

/**
 * Represents a session neutralized by the physical Safety Car.
 *
 * <p>The no-arg constructor preserves the provisional 12.0-second DER estimate
 * for legacy callers; circuit-calibrated sessions provide track-specific
 * millisecond values.</p>
 */
public class SafetyCarState extends AbstractSessionState {

    public static final long DEFAULT_PIT_LANE_LOSS_MILLIS = 12_000L;

    public SafetyCarState() {
        super(DEFAULT_PIT_LANE_LOSS_MILLIS);
    }

    public SafetyCarState(long pitLaneLossMillis) {
        super(pitLaneLossMillis);
    }

    @Override
    public FlagStatus getFlagStatus() {
        return FlagStatus.SC;
    }

    @Override
    public double getFuelBurnMultiplier() {
        return 0.50;
    }

    @Override
    public double getLapPaceMultiplier() {
        return 1.45;
    }

    @Override
    public double getTireWearMultiplier() {
        return 0.25;
    }

    @Override
    public boolean isRaceProgressing() {
        return true;
    }

    @Override
    public boolean isDrsAllowed() {
        return false;
    }

    @Override
    public boolean isNeutralized() {
        return true;
    }
}
