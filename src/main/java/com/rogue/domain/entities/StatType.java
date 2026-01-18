package com.rogue.domain.entities;

/**
 * StatType — перечисление типов характеристик персонажа.
 * Используется для эликсиров и свитков, которые могут увеличивать
 * одну из трёх характеристик: здоровье, ловкость или силу.
 *
 * Каждая константа enum имеет displayName — для отображения.
 */
public enum StatType {
    HEALTH("Здоровье"),
    AGILITY("Ловкость"),
    STRENGTH("Сила");

    /** Имя для отображения на экране. */
    private final String displayName;

    StatType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() { return displayName; }
}
