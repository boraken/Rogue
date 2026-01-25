package com.rogue.domain.entities.items;

import com.rogue.domain.entities.Position;

/**
 * Treasure — сокровище. Имеет ценность (value), которая накапливается
 * и влияет на итоговый счёт в таблице рекордов.
 * Сокровища выпадают из побеждённых монстров (метод calculateLoot в CombatSystem)
 * и могут лежать на полу в комнатах.
 */
public class Treasure extends Item {

    /** Ценность сокровища (влияет на итоговый счёт). */
    private int value;

    public Treasure(String name, Position position, int value) {
        super(name, position);
        this.value = value;
    }

    @Override
    public ItemType getType() { return ItemType.TREASURE; }

    public int getValue() { return value; }
    public void setValue(int value) { this.value = value; }
}
