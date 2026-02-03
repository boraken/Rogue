package com.rogue.domain.entities;

/**
 * SessionStatistics — статистика одного прохождения (сессии) игры.
 * Хранит все метрики, которые отображаются в таблице рекордов (scoreboard).
 * Сортировка рекордов — по количеству сокровищ (treasures) по убыванию.
 * Интерфейс Comparable<T> — позволяет объектам «сравнивать» себя друг с другом.
 * Метод compareTo определяет порядок сортировки.
 * Это нужно для Collections.sort() и TreeSet, где элементы хранятся упорядоченно.
 */
public class SessionStatistics implements Comparable<SessionStatistics> {

    /** Суммарная ценность собранных сокровищ (критерий сортировки). */
    private int treasures;
    /** Достигнутый уровень подземелья. */
    private int level;
    /** Количество побеждённых врагов. */
    private int enemiesKilled;
    /** Количество съеденной еды. */
    private int foodConsumed;
    /** Количество выпитых эликсиров. */
    private int elixirsDrunk;
    /** Количество прочитанных свитков. */
    private int scrollsRead;
    /** Количество успешных атак. */
    private int attacks;
    /** Количество промахов. */
    private int misses;
    /** Количество пройденных клеток. */
    private int moves;

    public SessionStatistics() {
        // Все поля по умолчанию 0.
    }

    /**
     * compareTo — метод интерфейса Comparable. Определяет «естественный порядок» объектов.
     * Возвращает:
     *      отрицательное число, если this < other;
     *      ноль               , если равны;
     *      положительное      , если this > other.
     * Сортировка по убыванию сокровищ (other.treasures - this.treasures).
     * Если other.treasures > this.treasures, результат > 0, и other встанет раньше.
     */
    @Override
    public int compareTo(SessionStatistics other) {
        return Integer.compare(other.treasures, this.treasures);
    }

    // ==================== ГЕТТЕРЫ И СЕТТЕРЫ ====================

    public int getTreasures() { return treasures; }
    public void setTreasures(int v) { this.treasures = v; }
    public void addTreasures(int v) { this.treasures += v; }

    public int getLevel() { return level; }
    public void setLevel(int v) { this.level = v; }

    public int getEnemiesKilled() { return enemiesKilled; }
    public void incrementEnemiesKilled() { this.enemiesKilled++; }
    public void setEnemiesKilled(int v) { this.enemiesKilled = v; }

    public int getFoodConsumed() { return foodConsumed; }
    public void incrementFoodConsumed() { this.foodConsumed++; }
    public void setFoodConsumed(int v) { this.foodConsumed = v; }

    public int getElixirsDrunk() { return elixirsDrunk; }
    public void incrementElixirsDrunk() { this.elixirsDrunk++; }
    public void setElixirsDrunk(int v) { this.elixirsDrunk = v; }

    public int getScrollsRead() { return scrollsRead; }
    public void incrementScrollsRead() { this.scrollsRead++; }
    public void setScrollsRead(int v) { this.scrollsRead = v; }

    public int getAttacks() { return attacks; }
    public void incrementAttacks() { this.attacks++; }
    public void setAttacks(int v) { this.attacks = v; }

    public int getMisses() { return misses; }
    public void incrementMisses() { this.misses++; }
    public void setMisses(int v) { this.misses = v; }

    public int getMoves() { return moves; }
    public void incrementMoves() { this.moves++; }
    public void setMoves(int v) { this.moves = v; }
}
