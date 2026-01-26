package com.rogue.domain.entities;

import com.rogue.domain.GameConstants;
import com.rogue.domain.entities.items.Weapon;

import java.util.*;

/**
 * Player — класс игрока, управляемого пользователем.
 * Добавляет специфичные для игрока поля:
 *   - maxHealth (лимит восстановления здоровья едой)
 *   - backpack (инвентарь)
 *   - equippedWeapon (текущее оружие в руках)
 *   - buffs (активные временные эффекты от эликсиров)
 *   - collectedKeys (набор собранных цветных ключей)
 */
public class Player extends GameCharacter {

    /** Максимальное здоровье (лимит восстановления едой). */
    private int maxHealth;

    /** Рюкзак игрока со всеми собранными предметами. */
    private final Backpack backpack;

    /**
     * Экипированное оружие. null — если оружия нет (бой голыми руками).
     * При экипировке нового оружия старое падает на пол.
     */
    private Weapon equippedWeapon;

    /**
     * Список активных баффов от эликсиров.
     * Каждый ход длительность каждого баффа уменьшается (tick()).
     * Истёкшие баффы удаляются, а бонусы снимаются с характеристик.
     */
    private final List<Buff> buffs;

    /**
     * Набор собранных цветных ключей. Не занимают место в рюкзаке.
     * Ключ действует на весь уровень (открывает все двери этого цвета).
     */
    private final Set<DoorColor> collectedKeys;

    /**
     * Конструктор создаёт игрока с начальными характеристиками из GameConstants.
     *
     * @param position стартовая позиция на карте
     */
    public Player(Position position) {
        super(position,
              GameConstants.INITIAL_PLAYER_HEALTH,
              GameConstants.INITIAL_PLAYER_AGILITY,
              GameConstants.INITIAL_PLAYER_STRENGTH);
        this.maxHealth = GameConstants.INITIAL_PLAYER_MAX_HEALTH;
        this.backpack = new Backpack();
        this.equippedWeapon = null;
        this.buffs = new ArrayList<>();
        this.collectedKeys = EnumSet.noneOf(DoorColor.class);
    }

    /**
     * Конструктор для загрузки из сохранения — принимает все параметры явно.
     */
    public Player(Position position, double health, int agility, int strength,
                  int maxHealth, Weapon equippedWeapon) {
        super(position, health, agility, strength);
        this.maxHealth = maxHealth;
        this.backpack = new Backpack();
        this.equippedWeapon = equippedWeapon;
        this.buffs = new ArrayList<>();
        this.collectedKeys = EnumSet.noneOf(DoorColor.class);
    }

    // ==================== ГЕТТЕРЫ И СЕТТЕРЫ ====================

    public int getMaxHealth() { return maxHealth; }
    public void setMaxHealth(int maxHealth) {
        this.maxHealth = maxHealth;
        // Если максимум опустился ниже текущего здоровья (например, вампир
        // высосал часть жизненной силы) — текущее здоровье обрезается.
        // Без этого игрок мог иметь 400/300 HP, что логически некорректно.
        if (this.health > this.maxHealth) {
            this.health = this.maxHealth;
        }
    }

    public Backpack getBackpack() { return backpack; }

    // ==================== КЛЮЧИ  ====================

    /**
     * Добавляет цветной ключ в коллекцию.
     *
     * @param color цвет ключа
     */
    public void addKey(DoorColor color) { collectedKeys.add(color); }

    /**
     * Проверяет, есть ли у игрока ключ данного цвета.
     *
     * @param color цвет проверяемого ключа
     * @return true, если ключ есть
     */
    public boolean hasKey(DoorColor color) { return collectedKeys.contains(color); }

    /**
     * Возвращает неизменяемую копию набора собранных ключей.
     * Используется для отображения и сериализации.
     */
    public Set<DoorColor> getCollectedKeys() { return Collections.unmodifiableSet(collectedKeys); }

    /** Добавляет ключи при загрузке из сохранения. */
    public void addKeys(Collection<DoorColor> keys) { collectedKeys.addAll(keys); }

    /**
     * Очищает набор собранных ключей (при переходе на следующий уровень).
     * В DOOM ключи действуют только на текущем уровне.
     */
    public void clearKeys() { collectedKeys.clear(); }

    public Weapon getEquippedWeapon() { return equippedWeapon; }
    public void setEquippedWeapon(Weapon weapon) { this.equippedWeapon = weapon; }

    /** Возвращает силу оружия (0 если нет оружия). */
    public int getWeaponStrength() {
        return equippedWeapon != null ? equippedWeapon.getWeaponStrength() : 0;
    }

    public List<Buff> getBuffs() { return buffs; }

    // ==================== ЛОГИКА БАФФОВ ====================

    /**
     * Добавляет новый бафф от эликсира. Бонус сразу применяется к характеристике.
     *
     * @param buff новый бафф
     */
    public void addBuff(Buff buff) {
        buffs.add(buff);
        applyBuffBonus(buff, true);
    }

    /**
     * Обновляет все баффы: уменьшает длительность, удаляет истёкшие.
     * Вызывается каждый ход игры.
     */
    public void tickBuffs() {
        Iterator<Buff> it = buffs.iterator();
        while (it.hasNext()) {
            Buff buff = it.next();
            buff.tick();
            if (buff.isExpired()) {
                // Снимаем бонус при истечении эффекта.
                applyBuffBonus(buff, false);
                it.remove(); // Безопасное удаление через итератор.
            }
        }
    }

    /**
     * Применяет или снимает бонус баффа с характеристики.
     *
     * @param buff   бафф
     * @param apply  true — применить (+), false — снять (–)
     */
    private void applyBuffBonus(Buff buff, boolean apply) {
        // Множитель: +1 при применении, –1 при снятии.
        int multiplier = apply ? 1 : -1;
        int delta = buff.getIncrease() * multiplier;

        switch (buff.getStat()) {
            case HEALTH -> {
                this.maxHealth += delta;
                this.health += delta;
                if (this.health <= 0) {
                    this.health = 1;
                }
            }
            case AGILITY -> this.agility += delta;
            case STRENGTH -> this.strength += delta;
        }
    }

    /**
     * Восстанавливает здоровье на указанную величину, не превышая maxHealth.
     * Гарантирует, что здоровье не превысит максимум.
     *
     * @param amount количество восстановления
     */
    public void heal(int amount) {
        this.health = Math.min(this.health + amount, maxHealth);
    }

    /**
     * Перманентно увеличивает характеристику (от свитка).
     * В отличие от эликсира, эффект не истекает.
     *
     * @param stat     тип характеристики
     * @param increase величина увеличения
     */
    public void permanentBoost(StatType stat, int increase) {
        switch (stat) {
            case HEALTH -> {
                this.maxHealth += increase;
                this.health += increase;
            }
            case AGILITY -> this.agility += increase;
            case STRENGTH -> this.strength += increase;
        }
    }
}
