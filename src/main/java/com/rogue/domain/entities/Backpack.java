package com.rogue.domain.entities;

import com.rogue.domain.GameConstants;
import com.rogue.domain.entities.items.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Backpack — рюкзак игрока, хранящий собранные предметы.
 * Рюкзак скрывает внутреннюю структуру хранения (списки по типам)
 * и предоставляет методы для добавления/удаления/получения предметов.
 * Ограничение: максимум MAX_ITEMS_PER_TYPE (9) предметов каждого типа.
 */
public class Backpack {

    /** Список еды в рюкзаке. */
    private final List<Food> foods = new ArrayList<>();
    /** Список эликсиров. */
    private final List<Elixir> elixirs = new ArrayList<>();
    /** Список свитков. */
    private final List<Scroll> scrolls = new ArrayList<>();
    /** Список оружия. */
    private final List<Weapon> weapons = new ArrayList<>();
    /** Накопленное сокровище (суммарная ценность всех собранных Treasure). */
    private int treasureValue = 0;

    // ==================== МЕТОДЫ ДЛЯ ЕДЫ ====================

    /**
     * Добавляет еду в рюкзак, если есть место.
     * @param food предмет еды
     * @return true, если добавлено; false, если рюкзак полон для данного типа
     */
    public boolean addFood(Food food) {
        if (foods.size() >= GameConstants.MAX_ITEMS_PER_TYPE) return false;
        foods.add(food);
        return true;
    }

    /** Удаляет еду по индексу (0-based). */
    public Food removeFood(int index) {
        if (index < 0 || index >= foods.size()) return null;
        return foods.remove(index);
    }

    /** Возвращает неизменяемую копию списка еды. */
    public List<Food> getFoods() { return List.copyOf(foods); }
    public int getFoodCount() { return foods.size(); }

    // ==================== МЕТОДЫ ДЛЯ ЭЛИКСИРОВ ====================

    public boolean addElixir(Elixir elixir) {
        if (elixirs.size() >= GameConstants.MAX_ITEMS_PER_TYPE) return false;
        elixirs.add(elixir);
        return true;
    }

    public Elixir removeElixir(int index) {
        if (index < 0 || index >= elixirs.size()) return null;
        return elixirs.remove(index);
    }

    public List<Elixir> getElixirs() { return List.copyOf(elixirs); }
    public int getElixirCount() { return elixirs.size(); }

    // ==================== МЕТОДЫ ДЛЯ СВИТКОВ ====================

    public boolean addScroll(Scroll scroll) {
        if (scrolls.size() >= GameConstants.MAX_ITEMS_PER_TYPE) return false;
        scrolls.add(scroll);
        return true;
    }

    public Scroll removeScroll(int index) {
        if (index < 0 || index >= scrolls.size()) return null;
        return scrolls.remove(index);
    }

    public List<Scroll> getScrolls() { return List.copyOf(scrolls); }
    public int getScrollCount() { return scrolls.size(); }

    // ==================== МЕТОДЫ ДЛЯ ОРУЖИЯ ====================

    public boolean addWeapon(Weapon weapon) {
        if (weapons.size() >= GameConstants.MAX_ITEMS_PER_TYPE) return false;
        weapons.add(weapon);
        return true;
    }

    public Weapon removeWeapon(int index) {
        if (index < 0 || index >= weapons.size()) return null;
        return weapons.remove(index);
    }

    public List<Weapon> getWeapons() { return List.copyOf(weapons); }
    public int getWeaponCount() { return weapons.size(); }

    // ==================== СОКРОВИЩА ====================

    /** Добавляет ценность сокровища к накопленной сумме. */
    public void addTreasure(int value) { this.treasureValue += value; }
    public int getTreasureValue() { return treasureValue; }
    public void setTreasureValue(int value) { this.treasureValue = value; }

    /** Общее количество предметов во всех слотах (без учёта сокровищ). */
    public int getTotalItems() {
        return foods.size() + elixirs.size() + scrolls.size() + weapons.size();
    }

    // ==================== ПРЯМОЙ ДОСТУП (для сериализации) ====================

    /** Возвращает мутабельный список еды (только для Data-слоя при загрузке). */
    public List<Food> getFoodsMutable() { return foods; }
    public List<Elixir> getElixirsMutable() { return elixirs; }
    public List<Scroll> getScrollsMutable() { return scrolls; }
    public List<Weapon> getWeaponsMutable() { return weapons; }
}
