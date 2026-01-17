package com.rogue.domain.entities;

/**
 * Direction — перечисление возможных направлений движения.
 * Поля dx, dy — смещение координат при движении в данном направлении.
 */
public enum Direction {
    // Основные 4 направления (ортогональные).
    // dx=0,dy=-1 — движение ВВЕРХ (y уменьшается, т.к. (0,0) — левый верхний угол).
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0),

    // Диагональные направления — для движения вампира и Snake Mage.
    UP_LEFT(-1, -1),
    UP_RIGHT(1, -1),
    DOWN_LEFT(-1, 1),
    DOWN_RIGHT(1, 1),

    // Специальное значение — стоять на месте (без смещения).
    NONE(0, 0);

    /** Смещение по оси X (+ вправо, – влево). */
    private final int dx;
    /** Смещение по оси Y (+ вниз, – вверх). */
    private final int dy;

    /**
     * Конструктор enum. Вызывается для каждой константы при загрузке класса.
     * В enum конструктор всегда private (даже без явного указания модификатора).
     *
     * @param dx смещение по X
     * @param dy смещение по Y
     */
    Direction(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    /** Возвращает смещение по X. */
    public int dx() { return dx; }
    /** Возвращает смещение по Y. */
    public int dy() { return dy; }

    /**
     * Применяет направление к позиции — возвращает новую позицию после шага.
     *
     * @param pos исходная позиция
     * @return новая позиция после одного шага в данном направлении
     */
    public Position apply(Position pos) {
        return pos.offset(dx, dy);
    }

    /**
     * Проверяет, является ли направление диагональным.
     * Нужно для Snake Mage, который двигается только по диагонали.
     *
     * @return true, если оба смещения ненулевые (оба dx и dy != 0)
     */
    public boolean isDiagonal() {
        return dx != 0 && dy != 0;
    }

    /** Массив только ортогональных (основных 4) направлений. */
    public static final Direction[] CARDINAL = { UP, DOWN, LEFT, RIGHT };

    /** Массив только диагональных направлений. */
    public static final Direction[] DIAGONAL = { UP_LEFT, UP_RIGHT, DOWN_LEFT, DOWN_RIGHT };

    /** Массив всех 8 направлений (ортогональные + диагональные). */
    public static final Direction[] ALL_EIGHT = { UP, DOWN, LEFT, RIGHT, UP_LEFT, UP_RIGHT, DOWN_LEFT, DOWN_RIGHT };
}
