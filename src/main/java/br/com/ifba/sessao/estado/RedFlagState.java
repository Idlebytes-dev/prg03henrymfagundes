package br.com.ifba.sessao.estado;

/**
 * Represents a suspended race session under Red Flag conditions.
 *
 * <p>Lap progression, fuel burn and tire degradation are halted while the
 * session remains suspended.</p>
 */
public class RedFlagState extends AbstractSessionState {

    public static final long DEFAULT_PIT_LANE_LOSS_MILLIS = 0L;

    public RedFlagState() {
        super(DEFAULT_PIT_LANE_LOSS_MILLIS);
    }

    public RedFlagState(long pitLaneLossMillis) {
        super(pitLaneLossMillis);
    }

    @Override
    public FlagStatus getFlagStatus() {
        return FlagStatus.RED;
    }

    @Override
    public double getFuelBurnMultiplier() {
        return 0.0;
    }

    @Override
    public double getLapPaceMultiplier() {
        return 0.0;
    }

    @Override
    public double getTireWearMultiplier() {
        return 0.0;
    }

    @Override
    public boolean isRaceProgressing() {
        return false;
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
