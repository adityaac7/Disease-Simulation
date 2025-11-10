package DiseaseSimulation;

import javafx.scene.paint.Color;

/**
 * Represents the possible health states of an agent in the simulation.
 * Each state is associated with a specific color for GUI visualization.
 * This is type-safe and easily extensible.
 */
public enum State {
    VULNERABLE(Color.DODGERBLUE),
    EXPOSED(Color.ORANGE), //
    IMMUNE(Color.LIMEGREEN),
    SICK(Color.CRIMSON),
    DEAD(Color.BLACK);

    public final Color color;

    State(Color color) {
        this.color = color;
    }
}