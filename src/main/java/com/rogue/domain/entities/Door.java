package com.rogue.domain.entities;

/**
 * Door — дверь между комнатой и коридором.
 * Система цветных ключей в стиле DOOM:
 *   - Дверь имеет цвет DoorColor: RED, BLUE, GREEN, YELLOW.
 *   - Дверь блокирует проход, пока у игрока нет ключа того же цвета.
 *   - После открытия дверь остаётся открытой.
 *   - Переход на новый уровень сбрасывает наличие цветных ключей.
 * Дверь размещается на позиции дверного проёма (символ '+' —
 * пересечение коридора и стены комнаты).
 */
public class Door {

    /** Позиция двери на карте (дверной проём). */
    private final Position position;

    /** Цвет двери — определяет, какой ключ нужен для открытия. */
    private final DoorColor color;

    /** Флаг: дверь открыта (true) или заперта (false). */
    private boolean open;

    public Door(Position position, DoorColor color) {
        this.position = position;
        this.color = color;
        this.open = false; // Изначально заперта.
    }

    public Position getPosition() { return position; }
    public DoorColor getColor() { return color; }

    public boolean isOpen() { return open; }

    /**
     * Открывает дверь.
     */
    public void unlock() { this.open = true; }
}
