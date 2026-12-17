package br.com.ifba.sessao.estado;

/**
 * Represents a session running under green-flag conditions.
 *
 * <p>The no-arg constructor preserves the provisional 21.5-second DER estimate
 * for legacy callers; circuit-calibrated sessions provide track-specific
 * millisecond values.</p>
 */
public class GreenFlagState extends AbstractSessionState {

    public static final long DEFAULT_PIT_LANE_LOSS_MILLIS = 21_500L;

    public GreenFlagState() {
        super(DEFAULT_PIT_LANE_LOSS_MILLIS);
    }

    public GreenFlagState(long pitLaneLossMillis) {
        super(pitLaneLossMillis);
    }

    @Override
    public FlagStatus getFlagStatus() {
        return FlagStatus.GREEN;
    }

    @Override
    public double getFuelBurnMultiplier() {
        return 1.0;
    }

    @Override
    public double getLapPaceMultiplier() {
        return 1.0;
    }

    @Override
    public double getTireWearMultiplier() {
        return 1.0;
    }

    @Override
    public boolean isRaceProgressing() {
        return true;
    }

    @Override
    public boolean isDrsAllowed() {
        return true;
    }

    @Override
    public boolean isNeutralized() {
        return false;
    }
}
