package DiseaseSimulation;

/**
 * Marker interface for messages exchanged between agents.
 * Implementations represent distinct message types that can be routed
 * through agent mailboxes and handled with type-specific logic.
 * <p>
 * Keeping messages as a small hierarchy enables clear, type-safe handling
 * without relying on string tags or ad hoc casting.
 */
public interface Message {
}
