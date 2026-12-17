package br.com.ifba.sessao.entity;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.sessao.estado.SessionState;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import java.util.Objects;
import java.util.Optional;

/**
 * Represents a motorsport session and the state currently governing it.
 *
 * <p>The session delegates state-specific pit-lane time-loss and race-physics
 * queries to its current {@link SessionState}. Legacy callers can still construct
 * a session with a standalone state; calibrated race sessions bind a
 * {@link CircuitProfile} so every flag transition uses track-specific values.</p>
 */
public class Session {
    private final CircuitProfile circuit;
    private final long customServiceMillis;
    private SessionState currentState;

    /**
     * Creates a session with its initial state (preserves legacy behavior).
     *
     * @param initialState state that governs the session initially
     * @throws NullPointerException if {@code initialState} is {@code null}
     */
    public Session(SessionState initialState) {
        this.circuit = null;
        this.customServiceMillis = 0L;
        this.currentState = Objects.requireNonNull(initialState);
    }

    /**
     * Creates a circuit-calibrated session initialized under the given flag.
     */
    public Session(CircuitProfile circuit, FlagStatus initialFlag, long customServiceMillis) {
        this.circuit = Objects.requireNonNull(circuit, "circuito é obrigatório");
        this.customServiceMillis = Math.max(0L, customServiceMillis);
        this.currentState = circuit.createSessionState(
                Objects.requireNonNull(initialFlag, "bandeira inicial é obrigatória"),
                this.customServiceMillis);
    }

    /**
     * Creates a circuit-calibrated session using the circuit's baseline service time.
     */
    public Session(CircuitProfile circuit, FlagStatus initialFlag) {
        this(circuit, initialFlag, Objects.requireNonNull(circuit).baselineServiceMillis());
    }

    /**
     * Changes the state that governs this session.
     *
     * @param newState state to use from this point onward
     * @throws NullPointerException if {@code newState} is {@code null}
     */
    public void changeState(SessionState newState) {
        this.currentState = Objects.requireNonNull(newState);
    }

    /**
     * Transitions this circuit-calibrated session to the requested flag status.
     */
    public void transitionTo(FlagStatus newFlag) {
        Objects.requireNonNull(newFlag, "nova bandeira é obrigatória");
        if (circuit == null) {
            throw new IllegalStateException("Sessão sem circuito associado; informe o SessionState concreto.");
        }
        changeState(circuit.createSessionState(newFlag, customServiceMillis));
    }

    /**
     * Returns the current session state object.
     */
    public SessionState getCurrentState() {
        return currentState;
    }

    /**
     * Returns the current canonical flag status.
     */
    public FlagStatus getFlagStatus() {
        return currentState.getFlagStatus();
    }

    /**
     * Returns the calibrated circuit attached to this session, if any.
     */
    public Optional<CircuitProfile> getCircuit() {
        return Optional.ofNullable(circuit);
    }

    /**
     * Returns the pit-lane time loss estimated by the current state in seconds.
     *
     * @return pit-lane time loss in seconds
     */
    public double getPitLaneLossSeconds() {
        return currentState.getPitLaneLossSeconds();
    }

    /**
     * Returns the pit-lane time loss estimated by the current state in integer milliseconds.
     */
    public long getPitLaneLossMillis() {
        return currentState.getPitLaneLossMillis();
    }
}
