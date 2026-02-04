package com.rogue.domain.generation;

import com.rogue.domain.GameConstants;
import com.rogue.domain.balance.DifficultyAdapter;
import com.rogue.domain.entities.*;
import com.rogue.domain.entities.enemies.*;
import com.rogue.domain.entities.items.*;

import java.util.*;

/**
 * LevelGenerator — генератор уровней подземелья.
 * Алгоритм генерации:
 *   1. Разделить карту на 9 секций (3×3).
 *   2. В каждой секции создать комнату случайного размера.
 *   3. Соединить комнаты коридорами (используя DSU для связности графа).
 *   4. Разместить игрока в случайной комнате (без монстров).
 *   5. Разместить монстров в остальных комнатах.
 *   6. Разместить предметы.
 *   7. Разместить выход в комнате, отличной от стартовой.
 * Концепция в соответствии с Single Responsibility Principle (SRP).
 * Генератор отвечает только за создание уровня.
 * Он не рисует карту (это View) и не сохраняет данные (это Data).
 */
public class LevelGenerator {

    /** Генератор случайных чисел. */
    private final Random random = new Random();

    /** Названия еды (как в C-коде). */
    private static final String[] FOOD_NAMES = {
        "Ration of the Ironclad", "Crimson Berry Cluster",
        "Loaf of the Forgotten Baker", "Smoked Wyrm Jerky",
        "Golden Apple of Vitality", "Hardtack of the Endless March",
        "Spiced Venison Strips", "Honeyed Nectar Bread",
        "Dried Mushrooms of the Deep"
    };

    /** Названия эликсиров. */
    private static final String[] ELIXIR_NAMES = {
        "Elixir of the Jade Serpent", "Potion of the Phantom's Breath",
        "Vial of Crimson Vitality", "Draught of the Frozen Star",
        "Elixir of the Shattered Mind", "Potion of the Wandering Soul",
        "Vial of Ember Essence", "Elixir of the Obsidian Veil",
        "Potion of the Howling Wind"
    };

    /** Названия свитков. */
    private static final String[] SCROLL_NAMES = {
        "Scroll of Shadowstep", "Parchment of Eternal Flame",
        "Manuscript of Forgotten Truths", "Scroll of Iron Will",
        "Vellum of the Void", "Scroll of Whispers",
        "Tome of the Lost King", "Scroll of Unseen Paths",
        "Parchment of Thunderous Roar"
    };

    /** Названия оружия. */
    private static final String[] WEAPON_NAMES = {
        "Blade of the Forgotten Dawn", "Obsidian Reaver",
        "Fang of the Shadow Wolf", "Ironclad Cleaver",
        "Crimson Talon", "Thunderstrike Maul",
        "Serpent's Kiss Dagger", "Voidrend Sword",
        "Ebonheart Spear"
    };

    /**
     * Генерирует новый уровень подземелья.
     *
     * @param levelNumber номер уровня (1-based)
     * @param player      игрок (нужен для размещения и масштабирования предметов)
     * @return сгенерированный уровень
     */
    public Level generate(int levelNumber, Player player, DifficultyAdapter difficultyAdapter) {
        Level level = new Level(levelNumber);

        // Шаг 1: Генерация комнат.
        generateRooms(level);

        // Шаг 2: Генерация коридоров (соединение комнат).
        generateCorridors(level);

        // Шаг 3: Размещение игрока в случайной стартовой комнате.
        int playerRoom = placePlayer(level, player);

        // Шаг 4: Генерация монстров (во всех комнатах кроме стартовой).
        generateMonsters(level, playerRoom, difficultyAdapter);

        // Шаг 5: Генерация предметов.
        generateItems(level, playerRoom, player, difficultyAdapter);

        // Шаг 6: Размещение выхода на следующий уровень.
        int exitRoom = generateExit(level, playerRoom);

        // Шаг 7: Генерация дверей и ключей.
        // DoorKeyGenerator ставит цветные двери между комнатами
        // и размещает ключи с BFS-проверкой отсутствия soft-lock'ов.
        new DoorKeyGenerator().generate(level, playerRoom);

        return level;
    }

    // ==================== ГЕНЕРАЦИЯ КОМНАТ ====================

    /**
     * Создаёт 9 комнат, по одной в каждой из 9 секций карты.
     * Карта делится на сетку 3×3 секций.
     * Каждая секция имеет размер REGION_WIDTH × REGION_HEIGHT.
     * Внутри секции комната размещается случайно (случайные размеры и позиция),
     * не выходя за границы секции.
     */
    private void generateRooms(Level level) {
        for (int i = 0; i < GameConstants.ROOMS_PER_LEVEL; i++) {
            // Определяем столбец и строку секции в сетке 3×3.
            int col = i % GameConstants.ROOMS_IN_WIDTH;
            int row = i / GameConstants.ROOMS_IN_WIDTH;

            // Случайные размеры комнаты в допустимых пределах.
            int w = randomRange(GameConstants.MIN_ROOM_WIDTH, GameConstants.MAX_ROOM_WIDTH);
            int h = randomRange(GameConstants.MIN_ROOM_HEIGHT, GameConstants.MAX_ROOM_HEIGHT);

            // Допустимый диапазон координат левого верхнего угла.
            // +1 и -1 обеспечивают зазор от границы секции.
            int minX = col * GameConstants.REGION_WIDTH + 1;
            int maxX = (col + 1) * GameConstants.REGION_WIDTH - w - 1;
            int minY = row * GameConstants.REGION_HEIGHT + 1;
            int maxY = (row + 1) * GameConstants.REGION_HEIGHT - h - 1;

            int x = randomRange(minX, maxX);
            int y = randomRange(minY, maxY);

            level.getRooms()[i] = new Room(x, y, w, h);
        }
    }

    // ==================== ГЕНЕРАЦИЯ КОРИДОРОВ (DSU) ====================

    /**
     * Соединяет комнаты коридорами, гарантируя связность графа.
     * Алгоритм: Kruskal-подобный подход с DSU (Disjoint Set Union).
     *   1. Создать список всех возможных рёбер (соседние комнаты в сетке).
     *   2. Перемешать рёбра случайно.
     *   3. Для каждого ребра: если комнаты ещё не связаны (DSU), создать коридор.
     * DSU (система непересекающихся множеств) — структура данных,
     * которая эффективно определяет, принадлежат ли два элемента
     * одному множеству, и может объединять множества.
     */
    private void generateCorridors(Level level) {
        // Собираем все возможные рёбра (пары соседних комнат).
        List<int[]> edges = new ArrayList<>();

        // Горизонтальные рёбра (комната i → комната i+1 в строке).
        for (int row = 0; row < GameConstants.ROOMS_IN_HEIGHT; row++) {
            for (int col = 0; col < GameConstants.ROOMS_IN_WIDTH - 1; col++) {
                int from = row * GameConstants.ROOMS_IN_WIDTH + col;
                edges.add(new int[]{from, from + 1});
            }
        }
        // Вертикальные рёбра (комната сверху → комната снизу).
        for (int row = 0; row < GameConstants.ROOMS_IN_HEIGHT - 1; row++) {
            for (int col = 0; col < GameConstants.ROOMS_IN_WIDTH; col++) {
                int from = row * GameConstants.ROOMS_IN_WIDTH + col;
                edges.add(new int[]{from, from + GameConstants.ROOMS_IN_WIDTH});
            }
        }

        // Перемешиваем рёбра для случайности генерации.
        Collections.shuffle(edges, random);

        // DSU-массивы: parent[i] — родитель элемента, rank[i] — ранг (для оптимизации).
        int[] parent = new int[GameConstants.ROOMS_PER_LEVEL];
        int[] rank = new int[GameConstants.ROOMS_PER_LEVEL];
        for (int i = 0; i < parent.length; i++) parent[i] = i;

        for (int[] edge : edges) {
            int u = edge[0], v = edge[1];
            // Если комнаты ещё не в одном множестве — соединяем коридором.
            if (find(parent, u) != find(parent, v)) {
                union(parent, rank, u, v);
                createCorridor(level, u, v);
                // Регистрируем связь между комнатами.
                level.addRoomConnection(u, v);
            }
        }
    }

    /**
     * DSU: find с сжатием пути (path compression).
     * Рекурсивно ищет корень множества и «прижимает» все узлы прямо к корню.
     * Это ускоряет последующие вызовы find для тех же элементов.
     */
    private int find(int[] parent, int x) {
        if (parent[x] != x) parent[x] = find(parent, parent[x]);
        return parent[x];
    }

    /**
     * DSU: union с ранговой эвристикой (union by rank).
     * Присоединяет дерево меньшего ранга к дереву большего ранга.
     * Это предотвращает вырождение дерева в линейную цепочку.
     */
    private void union(int[] parent, int[] rank, int a, int b) {
        a = find(parent, a);
        b = find(parent, b);
        if (rank[a] < rank[b]) { int t = a; a = b; b = t; }
        parent[b] = a;
        if (rank[a] == rank[b]) rank[a]++;
    }

    /**
     * Создаёт коридор между двумя комнатами.
     * Если комнаты соседние по горизонтали (|u-v|==1) — горизонтальный коридор.
     * Иначе — вертикальный коридор.
     *
     * Коридор может быть прямым (1 сегмент) или с изгибом (3 сегмента).
     */
    private void createCorridor(Level level, int u, int v) {
        Room roomU = level.getRooms()[u];
        Room roomV = level.getRooms()[v];

        if (Math.abs(u - v) == 1) {
            createHorizontalCorridor(level, roomU, roomV);
        } else {
            createVerticalCorridor(level, roomU, roomV);
        }
    }

    /**
     * Горизонтальный коридор: от правой стены roomU к левой стене roomV.
     * Выбираем случайную Y-координату на каждой стороне.
     * Если Y совпадают — прямой коридор. Иначе — Z-образный (3 сегмента).
     */
    private void createHorizontalCorridor(Level level, Room left, Room right) {
        // Точка выхода из левой комнаты (правая стена).
        int x1 = left.getX() + left.getWidth() - 1;
        int y1 = randomRange(left.getY() + 1, left.getY() + left.getHeight() - 2);

        // Точка входа в правую комнату (левая стена).
        int x2 = right.getX();
        int y2 = randomRange(right.getY() + 1, right.getY() + right.getHeight() - 2);

        if (y1 == y2) {
            // Прямой коридор — один горизонтальный сегмент.
            addCorridor(level, x1, y1, Math.abs(x2 - x1) + 1, 1);
        } else {
            // Z-образный коридор: горизонтальный → вертикальный → горизонтальный.
            int midX = randomRange(Math.min(x1, x2) + 1, Math.max(x1, x2) - 1);
            addCorridor(level, x1, y1, Math.abs(midX - x1) + 1, 1);
            addCorridor(level, midX, Math.min(y1, y2), 1, Math.abs(y2 - y1) + 1);
            addCorridor(level, midX, y2, Math.abs(x2 - midX) + 1, 1);
        }
    }

    /**
     * Вертикальный коридор: аналогично горизонтальному, но по вертикали.
     */
    private void createVerticalCorridor(Level level, Room top, Room bottom) {
        int y1 = top.getY() + top.getHeight() - 1;
        int x1 = randomRange(top.getX() + 1, top.getX() + top.getWidth() - 2);

        int y2 = bottom.getY();
        int x2 = randomRange(bottom.getX() + 1, bottom.getX() + bottom.getWidth() - 2);

        if (x1 == x2) {
            addCorridor(level, x1, y1, 1, Math.abs(y2 - y1) + 1);
        } else {
            int midY = randomRange(Math.min(y1, y2) + 1, Math.max(y1, y2) - 1);
            addCorridor(level, x1, y1, 1, Math.abs(midY - y1) + 1);
            addCorridor(level, Math.min(x1, x2), midY, Math.abs(x2 - x1) + 1, 1);
            addCorridor(level, x2, midY, 1, Math.abs(y2 - midY) + 1);
        }
    }

    /**
     * Добавляет сегмент коридора с «рамкой» (+2 к размерам, -1 к координатам).
     * Рамка — это стены коридора.
     */
    private void addCorridor(Level level, int x, int y, int w, int h) {
        level.getCorridors().add(new Corridor(x - 1, y - 1, w + 2, h + 2));
    }

    // ==================== РАЗМЕЩЕНИЕ ИГРОКА ====================

    /**
     * Размещает игрока в случайной комнате на случайной позиции внутри неё.
     *
     * @return индекс стартовой комнаты (в ней не будет монстров)
     */
    private int placePlayer(Level level, Player player) {
        int roomIndex = random.nextInt(GameConstants.ROOMS_PER_LEVEL);
        Room room = level.getRooms()[roomIndex];
        player.setPosition(randomInsideRoom(room));
        // Делаем стартовую комнату видимой.
        level.setRoomVisible(roomIndex);
        return roomIndex;
    }

    // ==================== ГЕНЕРАЦИЯ МОНСТРОВ ====================

    /**
     * Генерирует монстров во всех комнатах кроме стартовой.
     * Количество и сила монстров растут с номером уровня.
     */
    private void generateMonsters(Level level, int playerRoom, DifficultyAdapter difficultyAdapter) {
        int maxMonsters =  (int)((GameConstants.MAX_MONSTERS_PER_ROOM
                        + level.getLevelNumber() / GameConstants.LEVEL_DIFFICULTY_STEP) * difficultyAdapter.getMonsterMultiplier());

        // Типы монстров для генерации (без MIMIC — он генерируется отдельно).
        EnemyType[] standardTypes = {
            EnemyType.ZOMBIE, EnemyType.VAMPIRE, EnemyType.GHOST,
            EnemyType.OGRE, EnemyType.SNAKE_MAGE
        };

        for (int i = 0; i < GameConstants.ROOMS_PER_LEVEL; i++) {
            if (i == playerRoom) continue; // В стартовой комнате монстров нет

            Room room = level.getRooms()[i];
            int count = random.nextInt(maxMonsters + 1);

            for (int j = 0; j < count; j++) {
                EnemyType type = standardTypes[random.nextInt(standardTypes.length)];
                Position pos = findFreePositionInRoom(room, level);
                if (pos != null) {
                    room.getEnemies().add(new Enemy(type, pos, level.getLevelNumber()));
                }
            }
        }
    }

    // ==================== ГЕНЕРАЦИЯ ПРЕДМЕТОВ ====================

    /**
     * Генерирует предметы во всех комнатах кроме стартовой.
     * Количество предметов уменьшается с глубиной уровня.
     */
    private void generateItems(Level level, int playerRoom, Player player, DifficultyAdapter difficultyAdapter) {
        int maxConsumables = (int)((GameConstants.MAX_CONSUMABLES_PER_ROOM
                           - level.getLevelNumber() / GameConstants.LEVEL_DIFFICULTY_STEP) * difficultyAdapter.getItemMultiplier());
        if (maxConsumables < 0) maxConsumables = 0;

        for (int i = 0; i < GameConstants.ROOMS_PER_LEVEL; i++) {
            if (i == playerRoom) continue;

            Room room = level.getRooms()[i];
            int count = random.nextInt(maxConsumables + 1);

            for (int j = 0; j < count; j++) {
                Position pos = findFreePositionInRoom(room, level);
                if (pos == null) continue;

                // Случайный тип предмета: 0=еда, 1=эликсир, 2=свиток, 3=оружие.
                int type = random.nextInt(GameConstants.CONSUMABLE_TYPES_COUNT);
                Item item = switch (type) {
                    case 0 -> generateFood(pos, player);
                    case 1 -> generateElixir(pos, player);
                    case 2 -> generateScroll(pos, player);
                    case 3 -> generateWeapon(pos, player);
                    default -> generateFood(pos, player);
                };
                room.getItems().add(item);
            }

            // Сокровища добавляются чаще с глубиной.
            int treasureCount = level.getLevelNumber() / GameConstants.LEVEL_DIFFICULTY_STEP;
            for (int j = 0; j < treasureCount; j++) {
                Position pos = findFreePositionInRoom(room, level);
                if (pos != null) {
                    int value = randomRange(10, 50 + level.getLevelNumber() * 5);
                    room.getItems().add(new Treasure("Gold", pos, value));
                }
            }

            // Мимик размещается среди предметов (не среди монстров).
            // Шанс 50% на появление мимика в комнате.
            // Мимик хранится в room.getEnemies(), но пока isMimicking == true,
            // он отображается как предмет (тип определяется полем disguisedAs).
            // Игрок наступает на «предмет» → мимик раскрывается → бой.
            if (random.nextInt(2) == 0) {
                Position mimicPos = findFreePositionInRoom(room, level);
                if (mimicPos != null) {
                    room.getEnemies().add(
                        new Enemy(EnemyType.MIMIC, mimicPos, level.getLevelNumber()));
                }
            }
        }
    }

    // ==================== ФАБРИКИ ПРЕДМЕТОВ ====================

    private Food generateFood(Position pos, Player player) {
        int maxRegen = (int)(player.getHealth() * GameConstants.MAX_FOOD_REGEN_PERCENT / 100.0);
        if (maxRegen < 1) maxRegen = 1;
        return new Food(FOOD_NAMES[random.nextInt(FOOD_NAMES.length)], pos, randomRange(1, maxRegen));
    }

    private Elixir generateElixir(Position pos, Player player) {
        StatType stat = StatType.values()[random.nextInt(StatType.values().length)];
        int maxIncrease = switch (stat) {
            case HEALTH -> player.getMaxHealth() * GameConstants.MAX_FOOD_REGEN_PERCENT / 100;
            case AGILITY -> player.getAgility() * GameConstants.MAX_AGILITY_INCREASE_PERCENT / 100;
            case STRENGTH -> player.getStrength() * GameConstants.MAX_STRENGTH_INCREASE_PERCENT / 100;
        };
        if (maxIncrease < 1) maxIncrease = 1;
        int duration = randomRange(GameConstants.MIN_ELIXIR_DURATION, GameConstants.MAX_ELIXIR_DURATION);
        return new Elixir(ELIXIR_NAMES[random.nextInt(ELIXIR_NAMES.length)], pos, stat, randomRange(1, maxIncrease), duration);
    }

    private Scroll generateScroll(Position pos, Player player) {
        StatType stat = StatType.values()[random.nextInt(StatType.values().length)];
        int maxIncrease = switch (stat) {
            case HEALTH -> player.getMaxHealth() * GameConstants.MAX_FOOD_REGEN_PERCENT / 100;
            case AGILITY -> player.getAgility() * GameConstants.MAX_AGILITY_INCREASE_PERCENT / 100;
            case STRENGTH -> player.getStrength() * GameConstants.MAX_STRENGTH_INCREASE_PERCENT / 100;
        };
        if (maxIncrease < 1) maxIncrease = 1;
        return new Scroll(SCROLL_NAMES[random.nextInt(SCROLL_NAMES.length)], pos, stat, randomRange(1, maxIncrease));
    }

    private Weapon generateWeapon(Position pos, Player player) {
        int maxStr = GameConstants.MAX_WEAPON_STRENGTH;
        int s = randomRange(GameConstants.MIN_WEAPON_STRENGTH, maxStr);
        return new Weapon(WEAPON_NAMES[random.nextInt(WEAPON_NAMES.length)], pos, s);
    }

    // ==================== ГЕНЕРАЦИЯ ВЫХОДА ====================

    /**
     * Размещает выход в комнате, отличной от стартовой.
     */
    private int generateExit(Level level, int playerRoom) {
        int exitRoom;
        do {
            exitRoom = random.nextInt(GameConstants.ROOMS_PER_LEVEL);
        } while (exitRoom == playerRoom);

        Room room = level.getRooms()[exitRoom];
        Position exitPos = findFreePositionInRoom(room, level);
        if (exitPos == null) {
            exitPos = room.getCenter();
        }
        level.setExitPosition(exitPos);
        return exitRoom;
    }

    // ==================== ВСПОМОГАТЕЛЬНЫЕ ФУНКЦИИ ====================

    /**
     * Возвращает случайную свободную позицию внутри комнаты.
     * Свободная = не занята монстром или другим предметом.
     */
    private Position findFreePositionInRoom(Room room, Level level) {
        for (int attempt = 0; attempt < 50; attempt++) {
            Position pos = randomInsideRoom(room);
            if (!level.isOccupiedByEnemy(pos) && level.findItemAt(pos) == null) {
                return pos;
            }
        }
        return null; // Не нашли свободную позицию за 50 попыток.
    }

    /**
     * Случайная позиция внутри комнаты (не на стене).
     */
    private Position randomInsideRoom(Room room) {
        int x = randomRange(room.getX() + 1, room.getX() + room.getWidth() - 2);
        int y = randomRange(room.getY() + 1, room.getY() + room.getHeight() - 2);
        return new Position(x, y);
    }

    /**
     * Случайное целое число в диапазоне [min, max] (включительно).
     *
     * random.nextInt(bound) возвращает число от 0 (включительно) до bound (исключительно).
     * Чтобы получить [min, max], вычисляем: min + nextInt(max - min + 1).
     */
    private int randomRange(int min, int max) {
        if (min >= max) return min;
        return min + random.nextInt(max - min + 1);
    }
}
