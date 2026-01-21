package com.rogue.domain.entities.items;

import com.rogue.domain.entities.Position;

/**
 * Item — базовый абстрактный класс для всех предметов.
 * Все предметы имеют имя, тип и позицию на карте.
 * Конкретные предметы (Food, Elixir, Scroll, Weapon, Treasure) расширяют этот класс.
 * abstract getType() — каждый наследник определяет свой тип.
 */
public abstract class Item {

    /** Название предмета (напр. "Blade of the Forgotten Dawn"). */
    protected String name;

    /** Позиция предмета на карте. null, если предмет в рюкзаке. */
    protected Position position;

    protected Item(String name, Position position) {
        this.name = name;
        this.position = position;
    }

    /** Возвращает тип предмета (переопределяется в каждом наследнике). */
    public abstract ItemType getType();

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Position getPosition() { return position; }
    public void setPosition(Position position) { this.position = position; }
}
