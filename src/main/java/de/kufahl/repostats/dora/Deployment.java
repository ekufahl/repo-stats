package de.kufahl.repostats.dora;

import java.time.Instant;

/**
 * Ein Deployment zu einem Zeitpunkt.
 */
public record Deployment(Instant at) {
}
