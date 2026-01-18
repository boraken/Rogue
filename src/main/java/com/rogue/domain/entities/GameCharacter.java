package com.rogue.domain.entities;

/**
 * GameCharacter — базовый класс для всех персонажей (игрок и монстры).
 * Общие характеристики: здоровье, ловкость, сила, координаты.
 * Player и Enemy наследуют этот класс и добавляют свои специфичные поля.
 */
public abstract class GameCharacter {

    /** Текущая позиция на карте (x, y). */
    protected Position position;

    /** Текущее здоровье. При достижении 0 персонаж гибнет. */
    protected double health;

    /** Ловкость — влияет на шанс попадания (формула в CombatSystem). */
    protected int agility;

    /** Сила — влияет на урон (базовый урон без оружия). */
    protected int strength;

    /**
     * Конструктор базового класса.
     * Вызывается из конструкторов наследников через super(position, health, agility, strength).
     *
     * @param position начальная позиция
     * @param health   начальное здоровье
     * @param agility  начальная ловкость
     * @param strength начальная сила
     */
    protected GameCharacter(Position position, double health, int agility, int strength) {
        this.position = position;
        this.health = health;
        this.agility = agility;
        this.strength = strength;
    }

    public Position getPosition() { return position; }
    public void setPosition(Position position) { this.position = position; }

    public double getHealth() { return health; }
    public void setHealth(double health) { this.health = health; }

    public int getAgility() { return agility; }
    public void setAgility(int agility) { this.agility = agility; }

    public int getStrength() { return strength; }
    public void setStrength(int strength) { this.strength = strength; }

    /**
     * Проверяет, жив ли персонаж.
     * @return true, если здоровье больше 0
     */
    public boolean isAlive() {
        return health > 0;
    }

    /**
     * Наносит урон персонажу — вычитает damage из здоровья.
     * @param damage количество урона
     */
    public void takeDamage(double damage) {
        this.health -= damage;
        if (this.health < 0) {
            this.health = 0;
        }
    }
}
