package br.com.ifba.sessao.estado;

/**
 * Defines the behavior shared by race-session flag states.
 *
 * <p>Each state reports the pit-lane time loss and physical multipliers used by
 * the strategy engine. Legacy no-arg implementations retain the provisional DER
 * estimates, while circuit-calibrated constructors supply track-specific values.</p>
 */
public interface SessionState {

    /**
     * Returns the estimated pit-lane time loss for this state.
     *
     * @return pit-lane time loss in seconds
     */
    double getPitLaneLossSeconds();

    /**
     * Returns the pit-lane time loss in fixed-point integer milliseconds.
     *
     * @return pit-lane time loss in milliseconds
     */
    default long getPitLaneLossMillis() {
        return Math.round(getPitLaneLossSeconds() * 1000.0);
    }

    /**
     * Returns the canonical flag status represented by this state.
     *
     * @return flag status
     */
    default FlagStatus getFlagStatus() {
        return FlagStatus.GREEN;
    }

    /**
     * Returns the fuel burn multiplier relative to Green Flag racing pace (1.0).
     *
     * @return fuel burn factor (e.g. 1.0 Green, 0.65 VSC, 0.50 SC, 0.0 Red)
     */
    default double getFuelBurnMultiplier() {
        return 1.0;
    }

    /**
     * Returns the on-track lap pace multiplier relative to Green Flag pace.
     *
     * @return pace factor (1.0 Green, 1.35 VSC, 1.45 SC, 0.0 Red)
     */
    default double getLapPaceMultiplier() {
        return 1.0;
    }

    /**
     * Returns the tire degradation multiplier relative to Green Flag racing.
     *
     * @return tire wear factor
     */
    default double getTireWearMultiplier() {
        return 1.0;
    }

    /**
     * Indicates whether race laps advance under this state.
     *
     * @return {@code true} if cars complete laps; {@code false} when suspended
     */
    default boolean isRaceProgressing() {
        return true;
    }

    /**
     * Indicates whether DRS activation is permitted under this state.
     *
     * @return {@code true} only under Green Flag conditions
     */
    default boolean isDrsAllowed() {
        return false;
    }

    /**
     * Indicates whether the track is currently neutralized or suspended.
     *
     * @return {@code true} for VSC, SC, or Red Flag
     */
    default boolean isNeutralized() {
        return false;
    }

    /**
     * Returns the localized Brazilian Portuguese name of this flag state.
     *
     * @return display name in pt-BR
     */
    default String getDisplayNamePtBr() {
        return getFlagStatus().getNomePtBr();
    }
}
