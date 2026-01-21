package com.rogue.domain.entities.items;

import com.rogue.domain.entities.Position;

/**
 * Food — еда. При использовании восстанавливает здоровье игрока.
 *    toRegen — количество единиц здоровья, которое восстановит этот предмет.
 * Здоровье не может превысить максимум (regen_limit у игрока).
 * Еда расходуется (исчезает из рюкзака) при использовании.
 */
public class Food extends Item {

    /** Количество здоровья, восстанавливаемого при использовании. */
    private int toRegen;

    public Food(String name, Position position, int toRegen) {
        super(name, position);
        this.toRegen = toRegen;
    }

    @Override
    public ItemType getType() { return ItemType.FOOD; }

    public int getToRegen() { return toRegen; }
    public void setToRegen(int toRegen) { this.toRegen = toRegen; }
}
