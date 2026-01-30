package com.rogue.domain.entities.enemies;

import com.rogue.domain.GameConstants;

/**
 * EnemyType — перечисление типов монстров с их базовыми характеристиками.
 * enum с полями — каждая константа хранит уникальные параметры.
 * Это позволяет вынести всю конфигурацию монстров в одно место.
 *
 * Параметры каждого типа:
 *   - symbol: символ для отображения на карте
 *   - colorName: имя цвета (при использовании Lanterna в более высоких слоях)
 *   - baseHealth, baseAgility, baseStrength: начальные характеристики
 *   - hostility: уровень враждебности (определяет радиус обнаружения)
 */
public enum EnemyType {
    /**
     * Зомби: зелёный 'z'. Низкая ловкость, средняя сила и враждебность, высокое здоровье.
     * Двигается случайно в 4 направлениях (ортогонально).
     */
    ZOMBIE('z', "GREEN", 50, 25, 125, HostilityLevel.AVERAGE),

    /**
     * Вампир: красный 'v'. Высокая ловкость, враждебность, здоровье; средняя сила.
     * Первая атака игрока по вампиру всегда промахивается.
     * Успешная атака вампира снижает максимальное здоровье игрока.
     * Двигается во всех 8 направлениях.
     */
    VAMPIRE('v', "RED", 50, 75, 125, HostilityLevel.HIGH),

    /**
     * Призрак: белый 'g'. Высокая ловкость; низкие сила, враждебность, здоровье.
     * Телепортируется по комнате. Периодически становится невидимым.
     */
    GHOST('g', "WHITE", 75, 75, 25, HostilityLevel.LOW),

    /**
     * Огр: жёлтый 'O'. Двигается на 2 клетки за раз.
     * Очень высокие сила и здоровье. Отдыхает ход после каждой атаки.
     * После отдыха гарантированно контратакует. Низкая ловкость.
     */
    OGRE('O', "YELLOW", 150, 25, 100, HostilityLevel.AVERAGE),

    /**
     * Змей-маг: белый 's'. Очень высокая ловкость.
     * Двигается по диагонали, постоянно меняя направление.
     * Успешная атака может усыпить игрока на 1 ход.
     */
    SNAKE_MAGE('s', "WHITE", 100, 100, 30, HostilityLevel.HIGH),

    /**
     * Мимик: белый 'm'. Маскируется под предмет.
     * Высокая ловкость, низкая сила, высокое здоровье, низкая враждебность.
     */
    MIMIC('m', "WHITE", 120, 80, 20, HostilityLevel.LOW);

    private final char symbol;
    private final String colorName;
    private final double baseHealth;
    private final int baseAgility;
    private final int baseStrength;
    private final HostilityLevel hostility;

    EnemyType(char symbol, String colorName, double baseHealth, int baseAgility,
              int baseStrength, HostilityLevel hostility) {
        this.symbol = symbol;
        this.colorName = colorName;
        this.baseHealth = baseHealth;
        this.baseAgility = baseAgility;
        this.baseStrength = baseStrength;
        this.hostility = hostility;
    }

    public char getSymbol() { return symbol; }
    public String getColorName() { return colorName; }
    public double getBaseHealth() { return baseHealth; }
    public int getBaseAgility() { return baseAgility; }
    public int getBaseStrength() { return baseStrength; }
    public HostilityLevel getHostility() { return hostility; }

    /**
     * Возвращает радиус обнаружения игрока (в клетках) для данного типа монстра.
     * Зависит от уровня враждебности.
     */
    public int getHostilityRadius() {
        return hostility.getRadius();
    }
}
