package com.rogue.domain.entities.items;

import com.rogue.domain.entities.Position;

/**
 * Weapon — оружие. Влияет на формулу расчёта урона при атаке.
 *     weaponStrength — показатель силы оружия.
 * Формула урона с оружием: weaponStrength * (playerStrength + STRENGTH_ADDITION) / 100.
 * Без оружия: (playerStrength - STANDARD_STRENGTH) * STRENGTH_FACTOR.
 * При смене оружия текущее падает на пол в соседнюю клетку.
 * Оружие не расходуется — оно экипируется.
 */
public class Weapon extends Item {

    /** Сила оружия (влияет на урон). */
    private int weaponStrength;

    public Weapon(String name, Position position, int weaponStrength) {
        super(name, position);
        this.weaponStrength = weaponStrength;
    }

    @Override
    public ItemType getType() { return ItemType.WEAPON; }

    public int getWeaponStrength() { return weaponStrength; }
    public void setWeaponStrength(int weaponStrength) { this.weaponStrength = weaponStrength; }
}
