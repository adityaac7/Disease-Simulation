package DiseaseSimulation;

/**
 * Message indicating that an agent has been exposed to the disease.
 * Typically emitted by a sick agent and delivered to a vulnerable agent
 * through the simulation's messaging mechanism.
 * <p>
 * This type is a marker with no fields. It can be extended later to include
 * additional details such as source agent id, strain information, or
 * timestamp metadata if the model evolves.
 */
public class ExposureMessage implements Message {
    // Marker message; no payload at this time.
}
