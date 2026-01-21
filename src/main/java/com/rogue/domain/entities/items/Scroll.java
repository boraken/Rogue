package com.rogue.domain.entities.items;

import com.rogue.domain.entities.Position;
import com.rogue.domain.entities.StatType;

/**
 * Scroll — свиток. Перманентно увеличивает одну из характеристик игрока.
 * В отличие от эликсира, эффект свитка бессрочный.
 *    stat — какую характеристику усиливает.
 *    increase — на сколько единиц.
 * Свиток расходуется при использовании.
 */
public class Scroll extends Item {

    /** Тип характеристики, которую повышает свиток. */
    private StatType stat;
    /** Величина перманентного усиления. */
    private int increase;

    public Scroll(String name, Position position, StatType stat, int increase) {
        super(name, position);
        this.stat = stat;
        this.increase = increase;
    }

    @Override
    public ItemType getType() { return ItemType.SCROLL; }

    public StatType getStat() { return stat; }
    public int getIncrease() { return increase; }
}
