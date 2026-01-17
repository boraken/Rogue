package com.rogue.domain.entities;

/**
 * Position — неизменяемый класс координат объекта на карте.
 * Используется для хранения координат игрока, монстров, предметов, комнат, коридоров.
 * Координата (0,0) — левый верхний угол экрана.
 */
public record Position(int x, int y) {

    /**
     * Создаёт новую позицию, смещённую на (dx, dy) относительно текущей.
     *
     * @param dx смещение по горизонтали (+ вправо, – влево)
     * @param dy смещение по вертикали  (+ вниз,   – вверх)
     * @return новая позиция с координатами (x + dx, y + dy)
     */
    public Position offset(int dx, int dy) {
        return new Position(x + dx, y + dy);
    }

    /**
     * Манхэттенское расстояние до другой позиции.
     * |x1 - x2| + |y1 - y2| — используется для определения дальности
     * враждебности монстров и проверки соседства клеток.
     *
     * @param other другая позиция
     * @return расстояние в клетках (только горизонтальные/вертикальные шаги)
     */
    public int manhattanDistance(Position other) {
        return Math.abs(this.x - other.x) + Math.abs(this.y - other.y);
    }

    /**
     * Проверяет, является ли другая позиция соседней по горизонтали/вертикали.
     * Используется для определения контакта игрока с монстром (начало боя).
     *
     * @param other другая позиция
     * @return true, если расстояние ровно 1 клетка по одной оси
     */
    public boolean isAdjacentTo(Position other) {
        return manhattanDistance(other) == 1;
    }

    /**
     * Проверяет, является ли позиция соседней по диагонали.
     * Нужно для Змей-мага, который атакует и по диагонали.
     *
     * @param other другая позиция
     * @return true, если сосед по диагонали (|dx|==1 и |dy|==1)
     */
    public boolean isDiagonallyAdjacentTo(Position other) {
        return Math.abs(this.x - other.x) == 1 && Math.abs(this.y - other.y) == 1;
    }
}
