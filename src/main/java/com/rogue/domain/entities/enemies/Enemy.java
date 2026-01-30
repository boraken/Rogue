package com.rogue.domain.entities.enemies;

import com.rogue.domain.GameConstants;
import com.rogue.domain.entities.Direction;
import com.rogue.domain.entities.DoorColor;
import com.rogue.domain.entities.GameCharacter;
import com.rogue.domain.entities.Position;
import com.rogue.domain.entities.items.ItemType;

/**
 * Enemy — класс монстра в подземелье.
 *
 * Наследует GameCharacter (позиция, здоровье, ловкость, сила).
 * Добавляет специфичные для монстра поля:
 *   - type: тип монстра (определяет поведение, символ, цвет)
 *   - isChasing: преследует ли игрока в данный момент
 *   - lastDirection: последнее направление движения (для Змей-мага)
 *   - isVisible: видим ли монстр (для Ghost — периодическая невидимость)
 *   - isMimicking: маскируется ли под предмет (для Мимика)
 *   - disguisedAs: тип предмета, под который маскируется мимик
 *
 * Характеристики монстра масштабируются с уровнем подземелья:
 * каждый уровень добавляет MONSTER_DIFFICULTY_PERCENT к базовым статам.
 */
public class Enemy extends GameCharacter {

    /** Определяет поведение, символ и цвет. */
    private final EnemyType type;

    /** Монстр преследует игрока (враждебность сработала). */
    private boolean isChasing;

    /** Последнее направление движения (используется Змей-магом). */
    private Direction lastDirection;

    /** Видимость монстра (Ghost может быть невидимым). */
    private boolean isVisible;

    /** Маскировка мимика под предмет (Task 8). */
    private boolean isMimicking;

    /**
     * Тип предмета, под который маскируется мимик.
     * Когда isMimicking == true, мимик отображается на карте как предмет этого типа:
     * используется символ и цвет соответствующего ItemType.
     * При наступании на клетку мимик раскрывается, isMimicking становится false,
     * и начинается бой. null для не-мимиков.
     */
    private ItemType disguisedAs;

    // Цвет ключа, под который маскируется мимик (только если disguisedAs == KEY).
    // null для всех остальных типов маскировки.
    private DoorColor disguisedKeyColor;

    public DoorColor getDisguisedKeyColor() { return disguisedKeyColor; }
    public void setDisguisedKeyColor(DoorColor color) { this.disguisedKeyColor = color; }

    /**
     * Максимальное (начальное) здоровье монстра.
     * Хранится отдельно, т.к. текущее здоровье уменьшается в бою,
     * а для расчёта лута нужно именно начальное значение.
     */
    private final double maxHealth;

    /**
     * Создаёт монстра с характеристиками, масштабированными по уровню подземелья.
     *
     * @param type     тип монстра
     * @param position позиция на карте
     * @param levelNum номер уровня подземелья (для масштабирования сложности)
     */
    public Enemy(EnemyType type, Position position, int levelNum) {
        super(position,
              scaleByLevel(type.getBaseHealth(), levelNum),
              (int) scaleByLevel(type.getBaseAgility(), levelNum),
              (int) scaleByLevel(type.getBaseStrength(), levelNum));
        this.type = type;
        this.maxHealth = scaleByLevel(type.getBaseHealth(), levelNum);
        this.isChasing = false;
        this.lastDirection = Direction.NONE;
        this.isVisible = true;
        this.isMimicking = (type == EnemyType.MIMIC);
        // Мимик маскируется под случайный тип предмета.
        // ItemType.values() возвращает массив всех констант enum.
        // Выбираем одну из них случайно — она определяет символ и цвет на карте.
        if (type == EnemyType.MIMIC) {
            ItemType[] types = ItemType.values();
            this.disguisedAs = types[new java.util.Random().nextInt(types.length)];
        } else {
            this.disguisedAs = null;
        }
    }

    /**
     * Конструктор для загрузки из сохранения (все параметры явно).
     *
     * @param maxHealth   начальное здоровье монстра (для расчёта лута)
     * @param disguisedAs тип предмета, под который маскируется мимик (null для не-мимиков)
     */
    public Enemy(EnemyType type, Position position, double health, double maxHealth,
                 int agility, int strength, boolean isChasing, Direction lastDirection,
                 boolean isMimicking, ItemType disguisedAs) {
        super(position, health, agility, strength);
        this.type = type;
        this.maxHealth = maxHealth;
        this.isChasing = isChasing;
        this.lastDirection = lastDirection;
        this.isVisible = true;
        this.isMimicking = isMimicking;
        this.disguisedAs = disguisedAs;
    }

    /**
     * Масштабирует значение характеристики по номеру уровня.
     * Формула: base + base * (MONSTER_DIFFICULTY_PERCENT * levelNum) / 100.
     * На уровне 1 бонус = 2%, на уровне 10 = 20%, на уровне 21 = 42%.
     *
     * @param base     базовое значение
     * @param levelNum номер уровня
     * @return масштабированное значение
     */
    private static double scaleByLevel(double base, int levelNum) {
        int percentBonus = GameConstants.MONSTER_DIFFICULTY_PERCENT * levelNum;
        return base + base * percentBonus / 100.0;
    }

    // ==================== ГЕТТЕРЫ / СЕТТЕРЫ ====================

    public EnemyType getType() { return type; }
    /** Начальное (максимальное) здоровье — используется для расчёта лута. */
    public double getMaxHealth() { return maxHealth; }
    public boolean isChasing() { return isChasing; }
    public void setChasing(boolean chasing) { this.isChasing = chasing; }

    public Direction getLastDirection() { return lastDirection; }
    public void setLastDirection(Direction dir) { this.lastDirection = dir; }

    public boolean isVisible() { return isVisible; }
    public void setVisible(boolean visible) { this.isVisible = visible; }

    public boolean isMimicking() { return isMimicking; }
    public void setMimicking(boolean mimicking) { this.isMimicking = mimicking; }

    /**
     * Возвращает тип предмета, под который маскируется мимик.
     * null для всех не-мимиков и для раскрытых мимиков.
     */
    public ItemType getDisguisedAs() { return disguisedAs; }

    /** Символ для отображения на карте. */
    public char getSymbol() { return type.getSymbol(); }

    /** Имя цвета для Lanterna в более высоких слоях. */
    public String getColorName() { return type.getColorName(); }

    /** Радиус обнаружения игрока. */
    public int getHostilityRadius() { return type.getHostilityRadius(); }
}
