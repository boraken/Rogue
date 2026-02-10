package com.rogue.domain.generation;

import com.rogue.domain.GameConstants;
import com.rogue.domain.entities.*;
import com.rogue.domain.entities.enemies.Enemy;
import com.rogue.domain.entities.items.Item;
import com.rogue.domain.entities.items.ItemType;
import com.rogue.domain.entities.items.Key;

import java.awt.*;
import java.util.*;
import java.util.List;

/**
 * DoorKeyGenerator — генератор дверей и ключей.
 * Система цветных ключей для реализации в стиле DOOM:
 *   - Между некоторыми комнатами ставятся двери определённого цвета.
 *   - В доступных комнатах размещаются ключи для этих дверей.
 *   - После перехода на уровень ключи обнуляются.
 * BFS проверяет, что нет soft-lock'ов (ситуаций, когда ключ за запертой дверью).
 *
 * Алгоритм:
 *   1. Построить граф смежности комнат из Level.roomConnections
 *      (записанных при генерации коридоров в LevelGenerator).
 *   2. Строится граф комнат по глубине, начиная со стартовой комнаты - нулевая глубина,
 *      с помощью которого двери размещаются глубже, чем ключи.
 *   3. Возможность генерации дверей зависит от общей глубины связей комнат, соединенных в один граф.
 *   4. BFS от стартовой комнаты проверяет: можно ли собрать все ключи и дойти до выхода.
 *   5. Если проверка не проходит — откатываем и пробуем другую конфигурацию.
 *
 *    buildDepthMap(): вычисляет глубины расположения комнат относительно стартовой
 *    placeItemsByDepth(): рандомно размещает ключи на глубинах ближе к стартовой комнате,
 *                         в отличие от дверей, которые находятся на больших глубинах.
 */
public class DoorKeyGenerator {

    private final Random random = new Random();

    /**
     * Генерирует двери и ключи для уровня.
     *
     * @param level      уровень (уже сгенерированы комнаты и коридоры)
     * @param playerRoom индекс стартовой комнаты (где игрок)
     */
    public void generate(Level level, int playerRoom) {
        // Двери генерируются с первого уровня.
        // Все 4 цвета (RED, BLUE, GREEN, YELLOW) могут встретиться на любом уровне.

        // Шаг 1: Строим граф смежности комнат.
        List<List<Integer>> adjacency = buildAdjacencyFromConnections(level);

        // Создаем дополнительные наборы для последующей проверки софтлоков
        Map<Integer, DoorColor> mapDoors = new HashMap<>();  // будут добавляться двери с привязкой к номеру комнаты
        Map<Integer, DoorColor> mapKeys = new HashMap<>();   // будут добавляться ключи с привязкой к номеру комнаты

        // Шаг 2. Строим карту глубин, начиная со стартовой комнаты игрока.
        // Используем BFS (Breadth-First Search, поиск в ширину)
        // для обхода по уровням с группировкой комнат по глубинам
        Map<Integer, Set<Integer>> depthMap = buildDepthMap(adjacency, playerRoom);

        // Шаг 3. Пробуем сгенерировать валидную конфигурацию (до 20 попыток)
        for (int attempt = 0; attempt < 20; attempt++) {
            // Очищаем предыдущие попытки
            clearAllDoorsAndKeys(level);
            mapDoors.clear();
            mapKeys.clear();

            // Размещаем новые двери и ключи
            boolean success = placeItemsByDepth(level, depthMap, mapDoors, mapKeys);

            if (success && checkSolvability(level, playerRoom, mapDoors, mapKeys)) {
                // Собираем цвета дверей
                List<DoorColor> availableColors = new ArrayList<>();
                for (Door door : level.getDoors()) {
                    if (!availableColors.contains(door.getColor())) {
                        availableColors.add(door.getColor());
                    }
                }

                // Проходим по всем мимикам: если замаскирован под KEY — даём случайный цвет.
                if (!availableColors.isEmpty()) {
                    for (Enemy enemy : level.getAllEnemies()) {
                        if (enemy.isMimicking() && enemy.getDisguisedAs() == ItemType.KEY) {
                            enemy.setDisguisedKeyColor(
                                    availableColors.get(random.nextInt(availableColors.size())));
                        }
                    }
                }
                    return; // Валидная конфигурация найдена.
            }
        }
        // Если за 20 попыток не удалось — убираем все двери (защита от fallback).
        clearAllDoorsAndKeys(level);
    }

    // ==================== ГРАФ СМЕЖНОСТИ ====================

    /**
     * Строит граф смежности комнат из Level.getRoomConnections().
     *
     * @return adjacency[i] — список индексов комнат, смежных с комнатой i
     */
    private List<List<Integer>> buildAdjacencyFromConnections(Level level) {
        // Инициализируем пустой граф смежности для всех комнат.
        List<List<Integer>> adj = new ArrayList<>();
        for (int i = 0; i < GameConstants.ROOMS_PER_LEVEL; i++) {
            adj.add(new ArrayList<>());
        }

        // Заполняем из сохранённых связей (двунаправленный граф).
        for (int[] conn : level.getRoomConnections()) {
            int u = conn[0], v = conn[1];
            adj.get(u).add(v);
            adj.get(v).add(u);
        }
        return adj;
    }


    // ==================== РИСУЕМ ГРАФ КОМНАТ ПО ГЛУБИНЕ ДЛЯ ДВЕРЕЙ ====================

    /**
     * На основе списка смежности List<List<Integer>> adjacency,
     * используя BFS, находим кратчайшее расстояние от старта до любой комнаты
     * и группируем комнаты по глубинам в Map<Integer, Set<Integer>> depthMap:
     *              Integer - глубина;
     *              Set<Integer> - набор номеров комнат.
     * @return depthMap — карта глубин, начиная со стартовой комнаты startRoom.
     */
    private Map<Integer, Set<Integer>> buildDepthMap(List<List<Integer>> adj, int startRoom) {
        final int DEPTH_FOR_START_ROOM = 0;

        Map<Integer, Set<Integer>> depthMap = new HashMap<>();
        boolean[] visited = new boolean[adj.size()];
        Queue<int[]> queue = new LinkedList<>();    // [комната, глубина]

        visited[startRoom] = true;
        queue.offer(new int[]{startRoom, DEPTH_FOR_START_ROOM});

        while (!queue.isEmpty()) {
            int[] current = queue.poll();
            int room = current[0];
            int depth = current[1];

            // Добавляем комнату на её глубину
            depthMap.computeIfAbsent(depth, k -> new HashSet<>()).add(room);

            for (int neighbor : adj.get(room)) {
                if (!visited[neighbor]) {
                    visited[neighbor] = true;
                    queue.offer(new int[]{neighbor, depth + 1});
                }
            }
        }

        return depthMap;
    }


    // ==================== РАЗМЕЩЕНИЕ ДВЕРЕЙ И КЛЮЧЕЙ ====================

    /**
     * Реализация рандомного размещения ключей и дверей.
     */
    private boolean placeItemsByDepth(Level level, Map<Integer, Set<Integer>> depthMap,
                                   Map<Integer, DoorColor> mapDoors, Map<Integer, DoorColor> mapKeys) {
        // Определяем количество дверей по уровню игры
        int doorsCount = calculateDoorsCountByLevel(level.getLevelNumber());

        int maxDepth = depthMap.size() - 1;     // Максимальная глубина графа комнат

        // Проверяем, достаточно ли глубины
        if (maxDepth < 3) {
            return false;
        }

        // Минимальная глубина для дверей (не меньше 2, чтобы ключ мог быть на 1)
        int minDoorDepth = Math.max(maxDepth / 2, 2);

        // Получаем рандомный перечень доступных цветов
        List<DoorColor> availableColors = new ArrayList<>(Arrays.asList(DoorColor.values()));
        Collections.shuffle(availableColors, random);

        // Выбираем нужное количество цветов
        List<DoorColor> selectedColors = availableColors.subList(0, doorsCount);

        //Размещаем ключи и двери для каждого цвета
        int successCount = 0;
        for (DoorColor color : selectedColors) {
            if (placeKeyAndDoor(level, depthMap, color, minDoorDepth, maxDepth, mapDoors, mapKeys)) {
                successCount++;
            }
        }
        return successCount == doorsCount;
    }

    /**
     * Расчет количества дверей, в зависимости от уровня:
     *   Уровень 1–4:   2 двери
     *   Уровень 5–9:   3 двери
     *   Уровень 10+:   4 двери
     */
     private int calculateDoorsCountByLevel(int levelNumber){
        if (levelNumber <= 4) return 2;
        if (levelNumber <= 9) return 3;
        return 4;
     }

    /**
     * Глубина размещения ключей, относительно стартовой комнаты, всегда меньше глубины дверей.
     */
    private boolean placeKeyAndDoor(Level level, Map<Integer, Set<Integer>> depthMap,
                                    DoorColor color, int minDoorDepth, int maxDepth,
                                    Map<Integer, DoorColor> mapDoors,
                                    Map<Integer, DoorColor> mapKeys) {
        // Пробуем несколько раз найти подходящие комнаты
        for (int attempt = 0; attempt < 30; attempt++) {
            // Выбираем случайные глубины
            int doorDepth = random.nextInt(maxDepth - minDoorDepth + 1) + minDoorDepth; // от minDoorDepth до maxDepth
            int keyDepth = random.nextInt(doorDepth - 1) + 1; // от 1 до minDoorDepth-1

            // Получаем кандидаты комнат
            List<Integer> doorRoomCandidates = new ArrayList<>(depthMap.get(doorDepth));
            List<Integer> keyRoomCandidates = new ArrayList<>(depthMap.get(keyDepth));

            // Фильтруем
            doorRoomCandidates.removeAll(mapDoors.keySet());
            keyRoomCandidates.removeAll(mapKeys.keySet());

            if (doorRoomCandidates.isEmpty() || keyRoomCandidates.isEmpty()) {
                continue;
            }

            // Выбираем случайные комнаты
            int doorRoom = doorRoomCandidates.get(random.nextInt(doorRoomCandidates.size()));
            int keyRoom = keyRoomCandidates.get(random.nextInt(keyRoomCandidates.size()));

            // Пытаемся разместить
            if (placeDoor(level, doorRoom, color) && placeKey(level, keyRoom, color)) {
                mapDoors.put(doorRoom, color);
                mapKeys.put(keyRoom, color);
                return true;
            }

            level.getDoors().removeIf(s -> s.getColor().equals(color)); // удалить дверь, если ключ не был создан
            removeKey(level, color); // удалить ключ, если дверь не была создана
        }

        return false;
    }


    // ==================== РАЗМЕЩЕНИЕ КЛЮЧА ====================

    private boolean placeKey(Level level, int keyRoom, DoorColor color) {
        // Размещаем ключ в комнате.
        Room room = level.getRooms()[keyRoom];
        if (room == null) return false;

        Position keyPos = findFreePositionInRoom(room, level);
        if (keyPos == null) return false;

        room.getItems().add(new Key(keyPos, color));
        return true;
    }

    /**
     * Ищет свободную позицию внутри комнаты для размещения ключа.
     * Свободная = проходимая + не занята предметом или монстром.
     * Делаем до 50 случайных попыток, чтобы не зациклиться в маленькой или забитой комнате.
     */
    private Position findFreePositionInRoom(Room room, Level level) {
        for (int attempt = 0; attempt < 50; attempt++) {
            // Math.max(1, ...) — защита от nextInt(0), который выбрасывает исключение.
            int x = room.getX() + 1 + random.nextInt(Math.max(1, room.getWidth() - 2));
            int y = room.getY() + 1 + random.nextInt(Math.max(1, room.getHeight() - 2));
            Position pos = new Position(x, y);
            if (level.isPassable(pos) && level.findItemAt(pos) == null
                    && !level.isOccupiedByEnemy(pos)) {
                return pos;
            }
        }
        return null;
    }


    // ==================== РАЗМЕЩЕНИЕ ДВЕРИ ====================

    private boolean placeDoor(Level level, int DoorRoom, DoorColor color) {
        Position doorPos = findDoorwayOnRoomWall(level, DoorRoom);
        if (doorPos == null) {
            return false;
        }
        level.getDoors().add(new Door(doorPos, color));
        return true;
    }

    /**
     * Перебирает стены (периметр) комнаты и ищет клетку, которая является частью коридора (дверной проём).
     *
     * @param level     уровень
     * @param roomIndex индекс комнаты
     * @return позиция дверного проёма или null
     */
    private Position findDoorwayOnRoomWall(Level level, int roomIndex) {
        Room room = level.getRooms()[roomIndex];
        if (room == null) return null;

        // Перебираем периметр комнаты.
        for (int y = room.getY(); y < room.getY() + room.getHeight(); y++) {
            for (int x = room.getX(); x < room.getX() + room.getWidth(); x++) {
                // Проверяем: является ли эта клетка стеной?
                boolean isWall = (x == room.getX() || x == room.getX() + room.getWidth() - 1
                        || y == room.getY() || y == room.getY() + room.getHeight() - 1);
                if (!isWall) continue;

                Position pos = new Position(x, y);

                // Проверка позиции на другую дверь.
                if (level.findDoorAt(pos) != null) continue;

                // Клетка должна быть частью коридора — дверной проём
                for (Corridor cor : level.getCorridors()) {
                    if (cor.containsInside(pos)) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    // ==================== ВАЛИДАЦИЯ BFS ====================

    public boolean checkSolvability(Level level, int startRoom,
                                    Map<Integer, DoorColor> mapDoors,
                                    Map<Integer, DoorColor> mapKeys) {
        List<List<Integer>> adj = buildAdjacencyFromConnections(level);

        Set<DoorColor> collectedKeys = new HashSet<>();
        boolean[] visited = new boolean[adj.size()];
        boolean[] reachable = new boolean[adj.size()];

        // Изначально доступна только стартовая комната
        reachable[startRoom] = true;

        boolean changed;
        do {
            changed = false;

            // BFS из всех доступных комнат
            Arrays.fill(visited, false);
            Queue<Integer> queue = new LinkedList<>();

            // Добавляем все доступные комнаты
            for (int i = 0; i < reachable.length; i++) {
                if (reachable[i] && !visited[i]) {
                    visited[i] = true;
                    queue.add(i);
                }
            }

            // Обход
            while (!queue.isEmpty()) {
                int current = queue.poll();

                // Собираем ключи
                if (mapKeys.containsKey(current)) {
                    DoorColor keyColor = mapKeys.get(current);
                    if (collectedKeys.add(keyColor)) {
                        changed = true;
                    }
                }

                // Ищем новые достижимые комнаты
                for (int neighbor : adj.get(current)) {
                    if (visited[neighbor]) continue;

                    // Проверяем дверь
                    if (mapDoors.containsKey(neighbor)) {
                        DoorColor doorColor = mapDoors.get(neighbor);
                        if (collectedKeys.contains(doorColor)) {
                            // Можем открыть дверь
                            if (!reachable[neighbor]) {
                                reachable[neighbor] = true;
                                changed = true;
                            }
                            visited[neighbor] = true;
                            queue.add(neighbor);
                        }
                    } else {
                        // Нет двери
                        if (!reachable[neighbor]) {
                            reachable[neighbor] = true;
                            changed = true;
                        }
                        visited[neighbor] = true;
                        queue.add(neighbor);
                    }
                }
            }

        } while (changed); // Повторяем, пока открываются новые комнаты

        // Проверяем все ли комнаты достижимы
        for (int i = 0; i < reachable.length; i++) {
            if (!reachable[i]) {
                return false;
            }
        }
        return true;
    }

    // ==================== ДЛЯ ОЧИСТКИ ОТ КЛЮЧЕЙ И ДВЕРЕЙ ====================

    /**
     * Удаляет все ключи из комнат (для перегенерации при неудачной попытке).
     */
    private void clearAllDoorsAndKeys(Level level) {
        if (level == null) return;

        level.getDoors().clear();
        clearAllKeys(level);
    }

    private void clearAllKeys(Level level) {
        if (level == null) return;

        for (Room room : level.getRooms()) {
            if (room != null) {
                room.getItems().removeIf(item -> item instanceof Key);
            }
        }
    }

    private void removeKey(Level level, DoorColor color) {
        if (level == null || color == null) return;

        for (Room room : level.getRooms()) {
            if (room != null) {
                List<Item> items = room.getItems();
                if (items != null) {
                    items.removeIf(item -> {
                            if (item instanceof Key) {
                                return ((Key) item).getKeyColor().equals(color);
                            }
                            return false;
                    });
                }
            }
        }
    }
}