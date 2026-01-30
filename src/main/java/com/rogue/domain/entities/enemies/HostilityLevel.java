package com.rogue.domain.entities.enemies;

import com.rogue.domain.GameConstants;

/**
 * HostilityLevel — уровень враждебности монстра.
 *
 * Определяет радиус, в котором монстр замечает игрока и начинает преследование.
 * LOW — 2 клетки, AVERAGE — 4, HIGH — 6.
 */
public enum HostilityLevel {
    LOW(GameConstants.LOW_HOSTILITY_RADIUS),
    AVERAGE(GameConstants.AVERAGE_HOSTILITY_RADIUS),
    HIGH(GameConstants.HIGH_HOSTILITY_RADIUS);

    /** Радиус обнаружения (Манхэттенское расстояние). */
    private final int radius;

    HostilityLevel(int radius) {
        this.radius = radius;
    }

    public int getRadius() { return radius; }
}
