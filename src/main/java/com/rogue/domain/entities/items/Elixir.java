package com.rogue.domain.entities.items;

import com.rogue.domain.entities.Position;
import com.rogue.domain.entities.StatType;

/**
 * Elixir — эликсир. Временно увеличивает одну из характеристик игрока.
 *    stat — какую характеристику усиливает (HEALTH, AGILITY или STRENGTH).
 *    increase — на сколько единиц усиливает.
 *    duration — длительность эффекта в ходах.
 * Эликсир расходуется при использовании. После истечения duration бонус снимается (обрабатывается в Buff).
 */
public class Elixir extends Item {

    /** Тип усиливаемой характеристики. */
    private StatType stat;
    /** Величина усиления. */
    private int increase;
    /** Длительность эффекта (в ходах). */
    private int duration;

    public Elixir(String name, Position position, StatType stat, int increase, int duration) {
        super(name, position);
        this.stat = stat;
        this.increase = increase;
        this.duration = duration;
    }

    @Override
    public ItemType getType() { return ItemType.ELIXIR; }

    public StatType getStat() { return stat; }
    public int getIncrease() { return increase; }
    public int getDuration() { return duration; }
}
