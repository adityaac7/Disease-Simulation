package DiseaseSimulation;

import javafx.scene.paint.Color;

/**
 * Enumerates the health states an agent can occupy during the simulation.
 * Each state carries a display color for consistent visualization in the UI.
 * States are mutually exclusive and intended to model a typical progression
 * from vulnerable to exposed, sick, and then either immune or dead.
 */
public enum State {

    /** Not yet exposed and susceptible to infection. */
    VULNERABLE(Color.DODGERBLUE),

    /** Exposed but not yet sick; may progress to sick after incubation. */
    EXPOSED(Color.ORANGE),

    /** Recovered and assumed immune to further infection. */
    IMMUNE(Color.LIMEGREEN),

    /** Actively sick and capable of exposing nearby vulnerable agents. */
    SICK(Color.CRIMSON),

    /** Deceased; no longer participates in movement or transmission. */
    DEAD(Color.BLACK);

    /** Standard UI color associated with this state. */
    public final Color color;

    /**
     * Binds a display color to the state for rendering purposes.
     *
     * @param color UI color used to draw agents in this state
     */
    State(Color color) {
        this.color = color;
    }
}
