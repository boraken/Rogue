package com.rogue.domain.movement;

import com.rogue.domain.GameConstants;
import com.rogue.domain.entities.*;
import com.rogue.domain.entities.enemies.Enemy;

import java.util.Random;

/**
 * EnemyAI — логика перемещения монстров.
 *
 * Каждый тип монстра имеет свой паттерн движения:
 *   - Зомби: случайное ортогональное движение (1 клетка).
 *   - Вампир: случайное движение во всех 8 направлениях.
 *   - Призрак: телепортация на случайную клетку в комнате.
 *   - Огр: движение на 2 клетки в одном направлении.
 *   - Змеиный маг: диагональное движение со сменой направления.
 *   - Мимик: неподвижен, пока игрок не подойдёт.
 *
 * Если игрок в радиусе враждебности — монстр преследует (идёт к игроку).
 * Логика движения выбирается на основе типа монстра (switch по EnemyType).
 * Каждый case — отдельная «стратегия» движения.
 */
public class EnemyAI {

    private final Random random = new Random();
    private static final int MAX_MOVE_ATTEMPTS = 20;

    /**
     * Перемещает всех монстров на уровне.
     * Вызывается после каждого хода игрока (пошаговый режим).
     *
     * @param level  текущий уровень
     * @param player позиция игрока (для преследования)
     */
    public void moveAllEnemies(Level level, Player player) {
        for (Enemy enemy : level.getAllEnemies()) {
            if (!enemy.isAlive()) continue;
            moveEnemy(enemy, level, player);
        }
    }

    /**
     * Перемещает одного монстра.
     * Если игрок рядом (в радиусе враждебности) — преследует.
     * Иначе — двигается по своему паттерну.
     */
    private void moveEnemy(Enemy enemy, Level level, Player player) {
        // Замаскированный мимик неподвижен — он «лежит» как предмет.
        // Двигаться начинает только после раскрытия (isMimicking == false).
        if (enemy.isMimicking()) return;

        Position playerPos = player.getPosition();
        Position enemyPos = enemy.getPosition();

        // Проверяем, в радиусе ли игрок.
        int dist = enemyPos.manhattanDistance(playerPos);
        if (dist <= enemy.getHostilityRadius()) {
            enemy.setChasing(true);
        }

        Position newPos;
        if (enemy.isChasing()) {
            // Преследование: один шаг к игроку.
            newPos = chasePlayer(enemy, level, player);
        } else {
            // Паттерн движения по типу монстра.
            newPos = patternMove(enemy, level);
        }

        // Проверяем, что новая позиция не совпадает с игроком (нельзя наступить на игрока).
        if (newPos != null && !newPos.equals(playerPos)
            && !level.isOccupiedByEnemy(newPos)) {
            enemy.setPosition(newPos);
        }
    }

    /**
     * Один шаг преследования: двигаемся к игроку по кратчайшему пути, уменьшаем разницу координат.
     */
    private Position chasePlayer(Enemy enemy, Level level, Player player) {
        Position pos = enemy.getPosition();
        Position target = player.getPosition();

        int dx = Integer.signum(target.x() - pos.x());
        int dy = Integer.signum(target.y() - pos.y());

        // Пробуем двигаться по основной оси (большая разница).
        Position[] candidates;
        if (Math.abs(target.x() - pos.x()) >= Math.abs(target.y() - pos.y())) {
            candidates = new Position[]{
                new Position(pos.x() + dx, pos.y()),
                new Position(pos.x(), pos.y() + dy),
                new Position(pos.x() + dx, pos.y() + dy)
            };
        } else {
            candidates = new Position[]{
                new Position(pos.x(), pos.y() + dy),
                new Position(pos.x() + dx, pos.y()),
                new Position(pos.x() + dx, pos.y() + dy)
            };
        }

        for (Position c : candidates) {
            if (level.isPassable(c) && !level.isOccupiedByEnemy(c)) {
                return c;
            }
        }
        return null; // Нет доступного хода.
    }

    /**
     * Движение по паттерну типа монстра.
     */
    private Position patternMove(Enemy enemy, Level level) {
        return switch (enemy.getType()) {
            case ZOMBIE -> patternZombie(enemy, level);
            case VAMPIRE -> patternVampire(enemy, level);
            case GHOST -> patternGhost(enemy, level);
            case OGRE -> patternOgre(enemy, level);
            case SNAKE_MAGE -> patternSnake(enemy, level);
            case MIMIC -> patternZombie(enemy, level); // Раскрытый мимик двигается как зомби.
        };
    }

    /** Зомби: случайное ортогональное движение. */
    private Position patternZombie(Enemy enemy, Level level) {
        for (int i = 0; i < MAX_MOVE_ATTEMPTS; i++) {
            Direction dir = Direction.CARDINAL[random.nextInt(4)];
            Position newPos = dir.apply(enemy.getPosition());
            if (level.isPassable(newPos)) return newPos;
        }
        return null;
    }

    /** Вампир: случайное движение во всех 8 направлениях. */
    private Position patternVampire(Enemy enemy, Level level) {
        for (int i = 0; i < MAX_MOVE_ATTEMPTS; i++) {
            Direction dir = Direction.ALL_EIGHT[random.nextInt(8)];
            Position newPos = dir.apply(enemy.getPosition());
            if (level.isPassable(newPos)) return newPos;
        }
        return null;
    }

    /** Призрак: телепортация на случайную клетку в текущей комнате. */
    private Position patternGhost(Enemy enemy, Level level) {
        Room room = level.findRoomAt(enemy.getPosition());
        if (room == null) return null;

        for (int i = 0; i < MAX_MOVE_ATTEMPTS; i++) {
            int x = room.getX() + 1 + random.nextInt(room.getWidth() - 2);
            int y = room.getY() + 1 + random.nextInt(room.getHeight() - 2);
            Position newPos = new Position(x, y);
            if (level.isPassable(newPos) && !level.isOccupiedByEnemy(newPos)) {
                return newPos;
            }
        }
        return null;
    }

    /** Огр: движение на 2 клетки в одном ортогональном направлении. */
    private Position patternOgre(Enemy enemy, Level level) {
        for (int i = 0; i < MAX_MOVE_ATTEMPTS; i++) {
            Direction dir = Direction.CARDINAL[random.nextInt(4)];
            Position pos = enemy.getPosition();
            boolean valid = true;
            // Проверяем все 2 клетки пути.
            for (int step = 0; step < GameConstants.OGRE_STEP; step++) {
                pos = dir.apply(pos);
                if (!level.isPassable(pos) || level.isOccupiedByEnemy(pos)) {
                    valid = false;
                    break;
                }
            }
            if (valid) return pos;
        }
        return null;
    }

    /** Змей-маг: диагональное движение, постоянно меняя направление. */
    private Position patternSnake(Enemy enemy, Level level) {
        for (int i = 0; i < MAX_MOVE_ATTEMPTS; i++) {
            Direction dir = Direction.DIAGONAL[random.nextInt(4)];
            // Snake Mage не повторяет предыдущее направление.
            if (dir == enemy.getLastDirection()) continue;
            Position newPos = dir.apply(enemy.getPosition());
            if (level.isPassable(newPos)) {
                enemy.setLastDirection(dir);
                return newPos;
            }
        }
        // Если не получилось сменить направление — продолжаем в том же.
        if (enemy.getLastDirection() != Direction.NONE) {
            Position fallback = enemy.getLastDirection().apply(enemy.getPosition());
            if (level.isPassable(fallback)) return fallback;
        }
        return null;
    }
}
