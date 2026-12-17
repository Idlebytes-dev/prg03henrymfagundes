package br.com.ifba.sessao.estado;

/**
 * Represents a session neutralized by the Virtual Safety Car procedure.
 *
 * <p>The no-arg constructor preserves the provisional 12.0-second DER estimate
 * for legacy callers; circuit-calibrated sessions provide track-specific
 * millisecond values.</p>
 */
public class VirtualSafetyCarState extends AbstractSessionState {

    public static final long DEFAULT_PIT_LANE_LOSS_MILLIS = 12_000L;

    public VirtualSafetyCarState() {
        super(DEFAULT_PIT_LANE_LOSS_MILLIS);
    }

    public VirtualSafetyCarState(long pitLaneLossMillis) {
        super(pitLaneLossMillis);
    }

    @Override
    public FlagStatus getFlagStatus() {
        return FlagStatus.VSC;
    }

    @Override
    public double getFuelBurnMultiplier() {
        return 0.65;
    }

    @Override
    public double getLapPaceMultiplier() {
        return 1.35;
    }

    @Override
    public double getTireWearMultiplier() {
        return 0.45;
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
