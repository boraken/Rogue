package com.rogue.domain.entities;

/**
 * Buff — временный эффект от использования эликсира.
 *
 * Хранит величину усиления и оставшуюся длительность.
 * Каждый ход длительность уменьшается на 1.
 * Когда remainingTurns достигает 0, бонус снимается с персонажа.
 */
public class Buff {

    /** Тип усиливаемой характеристики. */
    private final StatType stat;
    /** На сколько единиц усилена характеристика. */
    private final int increase;
    /** Осталось ходов до окончания эффекта. */
    private int remainingTurns;

    public Buff(StatType stat, int increase, int remainingTurns) {
        this.stat = stat;
        this.increase = increase;
        this.remainingTurns = remainingTurns;
    }

    /** Уменьшает оставшуюся длительность на 1 ход. */
    public void tick() {
        if (remainingTurns > 0) remainingTurns--;
    }

    /** Проверяет, истёк ли эффект баффа. */
    public boolean isExpired() { return remainingTurns <= 0; }

    public StatType getStat() { return stat; }
    public int getIncrease() { return increase; }
    public int getRemainingTurns() { return remainingTurns; }
}
