package com.rogue.domain.entities;

import com.rogue.domain.GameConstants;
import com.rogue.domain.entities.enemies.Enemy;
import com.rogue.domain.entities.items.Item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Level — один уровень (этаж) подземелья.
 * Содержит:
 *   - rooms: массив из 9 комнат (3×3 сетка)
 *   - corridors: список сегментов коридоров, соединяющих комнаты
 *   - exitPosition: позиция выхода на следующий уровень (символ 'E')
 *   - levelNumber: номер уровня (1–21)
 * Уровень является контейнером для всех игровых объектов данного этажа.
 * Логика генерации уровня вынесена в LevelGenerator.
 */
public class Level {

    /** Номер уровня. */
    private int levelNumber;

    /** Массив комнат уровня. Индекс = row * ROOMS_IN_WIDTH + col. */
    private final Room[] rooms;

    /** Список сегментов коридоров уровня. */
    private final List<Corridor> corridors;

    /**
     * Список дверей уровня.
     * Двери размещаются на дверных проёмах - пересечение коридора и стены комнаты.
     */
    private final List<Door> doors;

    /**
     * Список соединений между комнатами.
     * Каждый элемент — массив из двух индексов комнат [u, v], означающий, что
     * между комнатами u и v существует коридор.
     * Коридоры хранятся как отдельные прямоугольные сегменты в corridors.
     */
    private final List<int[]> roomConnections;

    /** Позиция выхода на следующий уровень. */
    private Position exitPosition;

    /**
     * Массив видимости комнат для тумана войны (fog of war).
     * true — комната уже была посещена/видна игроку.
     */
    private final boolean[] visibleRooms;

    /**
     * Массив видимости коридоров для тумана войны.
     */
    private final boolean[] visibleCorridors;

    /**
     * Множество клеток, видимых из текущего порога (Ray-Casting + Bresenham).
     * Обновляется каждый ход в GameSession.updateVisibility().
     * Eсли set пуст — игрок не на пороге или порог ничего не видит.
     * Инициализируется Collections.emptySet() — синглтон-пустышка без выделения памяти.
     */
    private Set<Position> thresholdVisibleCells = Collections.emptySet();

    /**
     * Стоит ли игрок сейчас на пороге.
     * Хранится отдельно от thresholdVisibleCells, т.к. пустое множество возможно и при нахождении на пороге,
     * если ни одна клетка не попала в конус ±45°. Без этого флага нельзя было бы отличить
     * «не на пороге» от «на пороге, но конус пуст».
     */
    private boolean playerOnThreshold = false;

    public Level(int levelNumber) {
        this.levelNumber = levelNumber;
        this.rooms = new Room[GameConstants.ROOMS_PER_LEVEL];
        this.corridors = new ArrayList<>();
        this.doors = new ArrayList<>();
        this.roomConnections = new ArrayList<>();
        this.exitPosition = new Position(0, 0);
        this.visibleRooms = new boolean[GameConstants.ROOMS_PER_LEVEL];
        this.visibleCorridors = new boolean[GameConstants.MAX_PASSAGES];
    }

    // ==================== ПОИСК КОМНАТЫ ПО ПОЗИЦИИ ====================

    /**
     * Ищет комнату, которая содержит данную позицию (внутри, не на стене).
     * Возвращает null, если позиция не в комнате (в коридоре или нигде).
     *
     * @param pos позиция для поиска
     * @return комната или null
     */
    public Room findRoomAt(Position pos) {
        for (Room room : rooms) {
            if (room != null && room.containsInside(pos)) return room;
        }
        return null;
    }

    /**
     * Ищет комнату, в которой находится игрок, включая дверные проёмы.
     * Сначала проверяет containsInside (игрок внутри комнаты).
     * Если не нашли — проверяет containsIncludingWalls (игрок на стене/пороге).
     * Это позволяет видеть содержимое комнаты, стоя на пороге.
     *
     * @param pos позиция игрока
     * @return комната или null (игрок в коридоре вдали от комнат)
     */
    public Room findRoomAtOrDoorway(Position pos) {
        for (Room room : rooms) {
            if (room != null && room.containsInside(pos)) return room;
        }

        for (Room room : rooms) {
            if (room != null && room.containsIncludingWalls(pos)) return room;
        }
        return null;
    }

    /**
     * Возвращает индекс комнаты, содержащей данную позицию. -1 если не найдена.
     */
    public int findRoomIndexAt(Position pos) {
        for (int i = 0; i < rooms.length; i++) {
            if (rooms[i] != null && room_contains(rooms[i], pos)) return i;
        }
        return -1;
    }

    private boolean room_contains(Room room, Position pos) {
        return pos.x() >= room.getX() && pos.x() < room.getX() + room.getWidth()
                && pos.y() >= room.getY() && pos.y() < room.getY() + room.getHeight();
    }

    /**
     * Проверяет, можно ли пройти в данную позицию (не стена, не за пределами).
     * Позиция проходима, если она внутри хотя бы одной комнаты или коридора.
     *
     * @param pos проверяемая позиция
     * @return true, если позиция проходима
     */
    public boolean isPassable(Position pos) {

        // Запертая дверь блокирует движение всех — и игрока, и врагов
        if (isBlockedByLockedDoor(pos)) return false;

        // Проверяем комнаты
        for (Room room : rooms) {
            if (room != null && room.containsInside(pos)) return true;
        }
        // Проверяем коридоры
        for (Corridor corridor : corridors) {
            if (corridor.containsInside(pos)) return true;
        }
        return false;
    }

    /**
     * Проверяет, занята ли позиция монстром, кроме не затронутых игроком мимиков.
     */
    public boolean isOccupiedByEnemy(Position pos) {
        for (Room room : rooms) {
            if (room == null) continue;
            for (Enemy e : room.getEnemies()) {
                if (e.getPosition().equals(pos) && e.isAlive() && !e.isMimicking()) return true;
            }
        }
        return false;
    }

    /**
     * Ищет раскрытого (не замаскированного) монстра на данной позиции.
     * Замаскированные мимики пропускаются — их ищет findMimicAt().
     */
    public Enemy findEnemyAt(Position pos) {
        for (Room room : rooms) {
            if (room == null) continue;
            for (Enemy e : room.getEnemies()) {
                if (e.getPosition().equals(pos) && e.isAlive() && !e.isMimicking()) return e;
            }
        }
        return null;
    }

    /**
     * Ищет замаскированного мимика на данной позиции.
     * Вызывается при попытке игрока наступить на клетку: если на ней
     * «лежит предмет», который на самом деле мимик — этот метод его найдёт.
     * Обычные монстры и раскрытые мимики сюда не попадают.
     *
     * @param pos проверяемая позиция
     * @return замаскированный мимик или null
     */
    public Enemy findMimicAt(Position pos) {
        for (Room room : rooms) {
            if (room == null) continue;
            for (Enemy e : room.getEnemies()) {
                if (e.getPosition().equals(pos) && e.isAlive() && e.isMimicking()) return e;
            }
        }
        return null;
    }

    /**
     * Ищет предмет на данной позиции.
     */
    public Item findItemAt(Position pos) {
        for (Room room : rooms) {
            if (room == null) continue;
            for (Item item : room.getItems()) {
                if (item.getPosition() != null && item.getPosition().equals(pos)) return item;
            }
        }
        return null;
    }

    /**
     * Удаляет предмет из комнаты (когда игрок его подбирает).
     */
    public void removeItem(Item item) {
        for (Room room : rooms) {
            if (room == null) continue;
            room.getItems().remove(item);
        }
    }

    /**
     * Удаляет мёртвых монстров со всех комнат.
     */
    public void removeDeadEnemies() {
        for (Room room : rooms) {
            if (room == null) continue;
            room.getEnemies().removeIf(e -> !e.isAlive());
        }
    }

    /**
     * Собирает всех живых монстров уровня в один список.
     */
    public List<Enemy> getAllEnemies() {
        List<Enemy> all = new ArrayList<>();
        for (Room room : rooms) {
            if (room != null) all.addAll(room.getEnemies());
        }
        return all;
    }

    // ==================== ВИДИМОСТЬ (ТУМАН ВОЙНЫ) ====================

    public void setRoomVisible(int index) {
        if (index >= 0 && index < visibleRooms.length) visibleRooms[index] = true;
    }

    public boolean isRoomVisible(int index) {
        return index >= 0 && index < visibleRooms.length && visibleRooms[index];
    }

    public void setCorridorVisible(int index) {
        if (index >= 0 && index < visibleCorridors.length) visibleCorridors[index] = true;
    }

    public boolean isCorridorVisible(int index) {
        return index >= 0 && index < visibleCorridors.length && visibleCorridors[index];
    }

    public boolean[] getVisibleRooms() { return visibleRooms; }
    public boolean[] getVisibleCorridors() { return visibleCorridors; }

    // ==================== ВИДИМОСТЬ ПОРОГА (RAY-CASTING) ====================

    /**
     * Устанавливает множество клеток, видимых из порога.
     * Вызывается из GameSession каждый ход.
     *
     * @param cells  множество видимых позиций (из FogOfWarSystem)
     * @param onThreshold true, если игрок стоит на пороге
     */
    public void setThresholdVisibility(Set<Position> cells, boolean onThreshold) {
        // Сохраняем ссылку на результат FogOfWarSystem.
        // Каждый ход создаётся новый Set.
        this.thresholdVisibleCells = cells;
        this.playerOnThreshold = onThreshold;
    }

    /**
     * Возвращает true, если позиция находится в области видимости порога.
     * Используется в GameView при рендеринге пола, предметов, врагов.
     * Метод contains у HashSet работает за O(1).
     *
     * @param pos проверяемая позиция
     * @return true, если pos видима из порога
     */
    public boolean isThresholdVisible(Position pos) {
        return thresholdVisibleCells.contains(pos);
    }

    /**
     * Возвращает true, если игрок стоит на пороге.
     * GameView использует этот флаг, чтобы выбрать режим рендеринга:
     *   - true  - рисовать только thresholdVisibleCells (конус ±45°);
     *   - false - рисовать комнату целиком (обычный режим).
     *
     * @return true, если игрок на пороге
     */
    public boolean isPlayerOnThreshold() {
        return playerOnThreshold;
    }

    /**
     * Возвращает множество всех клеток, видимых из порога.
     * GameView использует его для итерации при рендеринге пола.
     *
     * @return неизменяемая ссылка на текущее множество
     */
    public Set<Position> getThresholdVisibleCells() {
        return thresholdVisibleCells;
    }

    // ==================== ГЕТТЕРЫ / СЕТТЕРЫ ====================

    public int getLevelNumber() { return levelNumber; }
    public void setLevelNumber(int n) { this.levelNumber = n; }
    public Room[] getRooms() { return rooms; }
    public List<Corridor> getCorridors() { return corridors; }
    public List<Door> getDoors() { return doors; }
    public List<int[]> getRoomConnections() { return roomConnections; }

    /**
     * Регистрирует связь между двумя комнатами (вызывается при генерации коридора).
     *
     * @param u индекс первой комнаты
     * @param v индекс второй комнаты
     */
    public void addRoomConnection(int u, int v) {
        roomConnections.add(new int[]{u, v});
    }
    public Position getExitPosition() { return exitPosition; }
    public void setExitPosition(Position pos) { this.exitPosition = pos; }

    // ==================== ДВЕРИ (Task 6) ====================

    /**
     * Ищет дверь на данной позиции.
     *
     * @param pos проверяемая позиция
     * @return дверь или null, если на этой клетке нет двери
     */
    public Door findDoorAt(Position pos) {
        for (Door door : doors) {
            if (door.getPosition().equals(pos)) return door;
        }
        return null;
    }

    /**
     * Проверяет, заблокирована ли позиция запертой дверью.
     * Используется в GameSession при попытке игрока пройти на эту клетку.
     *
     * @param pos проверяемая позиция
     * @return true, если на позиции есть запертая дверь
     */
    public boolean isBlockedByLockedDoor(Position pos) {
        Door door = findDoorAt(pos);
        return door != null && !door.isOpen();
    }
}