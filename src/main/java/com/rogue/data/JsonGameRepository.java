package com.rogue.data;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import com.rogue.domain.entities.*;
import com.rogue.domain.entities.enemies.*;
import com.rogue.domain.entities.items.*;
import com.rogue.domain.repository.GameRepository;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.file.*;
import java.util.*;

public class JsonGameRepository implements GameRepository {

    /** Путь к файлу сохранения. */
    private final Path savePath;
    /** Путь к файлу таблицы рекордов. */
    private final Path scoreboardPath;

    /**
     * Gson — объект-сериализатор, настроенный через GsonBuilder.
     * setPrettyPrinting() — форматирует JSON с отступами (удобно для чтения).
     */
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Конструктор создаёт директорию для данных, если её нет.
     *
     * @param dataDir путь к директории с данными
     */
    public JsonGameRepository(String dataDir) {
        Path dir = Paths.get(dataDir);
        try {
            // Files.createDirectories — создаёт директорию и все родительские.
            Files.createDirectories(dir);
        } catch (IOException e) {
            // RuntimeException — непроверяемое исключение (unchecked).
            // Не обязательно указывать в throws. Используется для фатальных ошибок.
            throw new RuntimeException("Cannot create data directory: " + dir, e);
        }
        this.savePath = dir.resolve("save.json");
        this.scoreboardPath = dir.resolve("scoreboard.json");
    }

    // ==================== СОХРАНЕНИЕ ИГРЫ ====================

    /**
     * Сохраняет состояние игры в save.json.
     * Преобразует доменные объекты в DTO (Data Transfer Objects),
     * затем сериализует DTO в JSON через Gson.
     */
    @Override
    public void saveGame(Player player, Level level, SessionStatistics stats) {
        // JsonObject — изменяемый JSON-объект (аналог Map<String, JsonElement>).
        JsonObject root = new JsonObject();
        root.add("player", serializePlayer(player));
        root.add("level", serializeLevel(level));
        root.add("stats", gson.toJsonTree(stats));
        writeJson(savePath, root);
    }

    @Override
    public SaveData loadGame() {
        JsonObject root = readJson(savePath);
        if (root == null) return null;

        try {
            Player player = deserializePlayer(root.getAsJsonObject("player"));
            Level level = deserializeLevel(root.getAsJsonObject("level"));
            SessionStatistics stats = gson.fromJson(root.get("stats"), SessionStatistics.class);
            return new SaveData(player, level, stats);
        } catch (Exception e) {
            System.err.println("Error loading save: " + e.getMessage());
            return null;
        }
    }

    @Override
    public void deleteSave() {
        try { Files.deleteIfExists(savePath); } catch (IOException ignored) {}
    }

    @Override
    public boolean hasSave() {
        return Files.exists(savePath);
    }

    // ==================== ТАБЛИЦА РЕКОРДОВ ====================

    @Override
    public void saveSessionToScoreboard(SessionStatistics stats) {
        List<SessionStatistics> board = loadScoreboard();
        board.add(stats);
        // TypeToken — способ Gson'а обойти type erasure (стирание типов) для дженериков.
        // В рантайме Java не знает, что List<SessionStatistics> — именно SessionStatistics.
        // TypeToken сохраняет эту информацию через анонимный подкласс.
        writeJson(scoreboardPath, gson.toJsonTree(board));
    }

    @Override
    public List<SessionStatistics> loadScoreboard() {
        try {
            if (!Files.exists(scoreboardPath)) return new ArrayList<>();
            String json = Files.readString(scoreboardPath);
            Type listType = new TypeToken<List<SessionStatistics>>(){}.getType();
            List<SessionStatistics> result = gson.fromJson(json, listType);
            return result != null ? result : new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    // ==================== СЕРИАЛИЗАЦИЯ ИГРОКА ====================

    private JsonObject serializePlayer(Player player) {
        JsonObject obj = new JsonObject();
        obj.add("position", serializePosition(player.getPosition()));
        obj.addProperty("health", player.getHealth());
        obj.addProperty("agility", player.getAgility());
        obj.addProperty("strength", player.getStrength());
        obj.addProperty("maxHealth", player.getMaxHealth());
        obj.addProperty("weaponStrength",
                player.getEquippedWeapon() != null ? player.getEquippedWeapon().getWeaponStrength() : 0);
        obj.addProperty("weaponName",
                player.getEquippedWeapon() != null ? player.getEquippedWeapon().getName() : "");

        // Сериализация рюкзака.
        JsonObject backpack = new JsonObject();
        backpack.add("foods", gson.toJsonTree(player.getBackpack().getFoods()));
        backpack.add("elixirs", gson.toJsonTree(player.getBackpack().getElixirs()));
        backpack.add("scrolls", gson.toJsonTree(player.getBackpack().getScrolls()));
        backpack.add("weapons", gson.toJsonTree(player.getBackpack().getWeapons()));
        backpack.addProperty("treasureValue", player.getBackpack().getTreasureValue());
        obj.add("backpack", backpack);

        // Сериализация баффов.
        obj.add("buffs", gson.toJsonTree(player.getBuffs()));

        // Ключи хранятся как массив строковых имён DoorColor enum.
        JsonArray keysArr = new JsonArray();
        for (DoorColor dc : player.getCollectedKeys()) {
            keysArr.add(dc.name());
        }
        obj.add("collectedKeys", keysArr);

        return obj;
    }

    private Player deserializePlayer(JsonObject obj) {
        Position pos = deserializePosition(obj.getAsJsonObject("position"));
        double health = obj.get("health").getAsDouble();
        int agility = obj.get("agility").getAsInt();
        int strength = obj.get("strength").getAsInt();
        int maxHealth = obj.get("maxHealth").getAsInt();
        int weaponStr = obj.get("weaponStrength").getAsInt();
        String weaponName = obj.has("weaponName") ? obj.get("weaponName").getAsString() : "";

        Weapon equipped = weaponStr > 0 ? new Weapon(weaponName, null, weaponStr) : null;
        Player player = new Player(pos, health, agility, strength, maxHealth, equipped);

        // Восстановление рюкзака.
        JsonObject bp = obj.getAsJsonObject("backpack");
        if (bp != null) {
            deserializeBackpackItems(player.getBackpack(), bp);
            if (bp.has("treasureValue")) {
                player.getBackpack().setTreasureValue(bp.get("treasureValue").getAsInt());
            }
        }

        // Восстановление баффов.
        if (obj.has("buffs")) {
            Type buffListType = new TypeToken<List<Buff>>(){}.getType();
            List<Buff> buffs = gson.fromJson(obj.get("buffs"), buffListType);
            if (buffs != null) player.getBuffs().addAll(buffs);
        }

        // Task 6: Восстановление собранных ключей.
        if (obj.has("collectedKeys")) {
            List<DoorColor> keys = new ArrayList<>();
            for (JsonElement el : obj.getAsJsonArray("collectedKeys")) {
                keys.add(DoorColor.valueOf(el.getAsString()));
            }
            player.addKeys(keys);
        }

        return player;
    }

    private void deserializeBackpackItems(Backpack backpack, JsonObject bp) {
        if (bp.has("foods")) {
            JsonArray arr = bp.getAsJsonArray("foods");
            for (JsonElement el : arr) {
                Food f = gson.fromJson(el, Food.class);
                backpack.addFood(f);
            }
        }
        if (bp.has("elixirs")) {
            JsonArray arr = bp.getAsJsonArray("elixirs");
            for (JsonElement el : arr) {
                Elixir e = gson.fromJson(el, Elixir.class);
                backpack.addElixir(e);
            }
        }
        if (bp.has("scrolls")) {
            JsonArray arr = bp.getAsJsonArray("scrolls");
            for (JsonElement el : arr) {
                Scroll s = gson.fromJson(el, Scroll.class);
                backpack.addScroll(s);
            }
        }
        if (bp.has("weapons")) {
            JsonArray arr = bp.getAsJsonArray("weapons");
            for (JsonElement el : arr) {
                Weapon w = gson.fromJson(el, Weapon.class);
                backpack.addWeapon(w);
            }
        }
    }

    // ==================== СЕРИАЛИЗАЦИЯ УРОВНЯ ====================

    private JsonObject serializeLevel(Level level) {
        JsonObject obj = new JsonObject();
        obj.addProperty("levelNumber", level.getLevelNumber());
        obj.add("exitPosition", serializePosition(level.getExitPosition()));

        // Комнаты.
        JsonArray roomsArr = new JsonArray();
        for (Room room : level.getRooms()) {
            if (room == null) { roomsArr.add(JsonNull.INSTANCE); continue; }
            JsonObject rObj = new JsonObject();
            rObj.addProperty("x", room.getX());
            rObj.addProperty("y", room.getY());
            rObj.addProperty("width", room.getWidth());
            rObj.addProperty("height", room.getHeight());

            // Монстры.
            JsonArray enemiesArr = new JsonArray();
            for (Enemy e : room.getEnemies()) {
                JsonObject eObj = new JsonObject();
                eObj.addProperty("type", e.getType().name());
                eObj.add("position", serializePosition(e.getPosition()));
                eObj.addProperty("health", e.getHealth());
                eObj.addProperty("maxHealth", e.getMaxHealth());
                eObj.addProperty("agility", e.getAgility());
                eObj.addProperty("strength", e.getStrength());
                eObj.addProperty("isChasing", e.isChasing());
                eObj.addProperty("lastDirection", e.getLastDirection().name());
                eObj.addProperty("isMimicking", e.isMimicking());
                // disguisedAs может быть null для не-мимиков.
                if (e.getDisguisedAs() != null) {
                    eObj.addProperty("disguisedAs", e.getDisguisedAs().name());
                }
                // Цвет ключа, под который маскируется мимик (Task 6 + Task 8).
                if (e.getDisguisedKeyColor() != null) {
                    eObj.addProperty("disguisedKeyColor", e.getDisguisedKeyColor().name());
                }
                enemiesArr.add(eObj);
            }
            rObj.add("enemies", enemiesArr);

            // Предметы.
            JsonArray itemsArr = new JsonArray();
            for (Item item : room.getItems()) {
                itemsArr.add(serializeItem(item));
            }
            rObj.add("items", itemsArr);

            roomsArr.add(rObj);
        }
        obj.add("rooms", roomsArr);

        // Коридоры.
        JsonArray corsArr = new JsonArray();
        for (Corridor c : level.getCorridors()) {
            JsonObject cObj = new JsonObject();
            cObj.addProperty("x", c.getX());
            cObj.addProperty("y", c.getY());
            cObj.addProperty("width", c.getWidth());
            cObj.addProperty("height", c.getHeight());
            corsArr.add(cObj);
        }
        obj.add("corridors", corsArr);

        // Видимость.
        obj.add("visibleRooms", gson.toJsonTree(level.getVisibleRooms()));
        obj.add("visibleCorridors", gson.toJsonTree(level.getVisibleCorridors()));

        // Task 6: Двери.
        JsonArray doorsArr = new JsonArray();
        for (Door door : level.getDoors()) {
            JsonObject dObj = new JsonObject();
            dObj.add("position", serializePosition(door.getPosition()));
            dObj.addProperty("color", door.getColor().name());
            dObj.addProperty("open", door.isOpen());
            doorsArr.add(dObj);
        }
        obj.add("doors", doorsArr);

        // Task 6 fix: Соединения между комнатами (для DoorKeyGenerator).
        // Без этого при загрузке сохранения DoorKeyGenerator не сможет
        // построить граф смежности (roomConnections используются вместо
        // сломанного определения связности по геометрии коридоров).
        JsonArray connsArr = new JsonArray();
        for (int[] conn : level.getRoomConnections()) {
            JsonArray pair = new JsonArray();
            pair.add(conn[0]);
            pair.add(conn[1]);
            connsArr.add(pair);
        }
        obj.add("roomConnections", connsArr);

        return obj;
    }

    private Level deserializeLevel(JsonObject obj) {
        int levelNum = obj.get("levelNumber").getAsInt();
        Level level = new Level(levelNum);
        level.setExitPosition(deserializePosition(obj.getAsJsonObject("exitPosition")));

        // Комнаты.
        JsonArray roomsArr = obj.getAsJsonArray("rooms");
        for (int i = 0; i < roomsArr.size(); i++) {
            JsonElement el = roomsArr.get(i);
            if (el.isJsonNull()) continue;
            JsonObject rObj = el.getAsJsonObject();
            Room room = new Room(rObj.get("x").getAsInt(), rObj.get("y").getAsInt(),
                                 rObj.get("width").getAsInt(), rObj.get("height").getAsInt());

            // Монстры.
            if (rObj.has("enemies")) {
                for (JsonElement eEl : rObj.getAsJsonArray("enemies")) {
                    JsonObject eObj = eEl.getAsJsonObject();
                    EnemyType type = EnemyType.valueOf(eObj.get("type").getAsString());
                    Position pos = deserializePosition(eObj.getAsJsonObject("position"));
                    Direction dir = Direction.valueOf(eObj.get("lastDirection").getAsString());
                    // Восстановление состояния маскировки мимика.
                    boolean mimicking = eObj.has("isMimicking") && eObj.get("isMimicking").getAsBoolean();
                    ItemType disguise = null;
                    if (eObj.has("disguisedAs")) {
                        disguise = ItemType.valueOf(eObj.get("disguisedAs").getAsString());
                    }
                    Enemy enemy = new Enemy(type, pos,
                        eObj.get("health").getAsDouble(),
                        eObj.has("maxHealth") ? eObj.get("maxHealth").getAsDouble() : eObj.get("health").getAsDouble(),
                        eObj.get("agility").getAsInt(),
                        eObj.get("strength").getAsInt(),
                        eObj.get("isChasing").getAsBoolean(), dir,
                        mimicking, disguise);
                    // Восстановление цвета ключа для мимика-ключа.
                    if (eObj.has("disguisedKeyColor")) {
                        enemy.setDisguisedKeyColor(
                                DoorColor.valueOf(eObj.get("disguisedKeyColor").getAsString()));
                    }
                    room.getEnemies().add(enemy);
                }
            }

            // Предметы.
            if (rObj.has("items")) {
                for (JsonElement iEl : rObj.getAsJsonArray("items")) {
                    Item item = deserializeItem(iEl.getAsJsonObject());
                    if (item != null) room.getItems().add(item);
                }
            }

            level.getRooms()[i] = room;
        }

        // Коридоры.
        if (obj.has("corridors")) {
            for (JsonElement cEl : obj.getAsJsonArray("corridors")) {
                JsonObject cObj = cEl.getAsJsonObject();
                level.getCorridors().add(new Corridor(
                    cObj.get("x").getAsInt(), cObj.get("y").getAsInt(),
                    cObj.get("width").getAsInt(), cObj.get("height").getAsInt()));
            }
        }

        // Видимость.
        if (obj.has("visibleRooms")) {
            boolean[] vr = gson.fromJson(obj.get("visibleRooms"), boolean[].class);
            System.arraycopy(vr, 0, level.getVisibleRooms(), 0,
                             Math.min(vr.length, level.getVisibleRooms().length));
        }
        if (obj.has("visibleCorridors")) {
            boolean[] vc = gson.fromJson(obj.get("visibleCorridors"), boolean[].class);
            System.arraycopy(vc, 0, level.getVisibleCorridors(), 0,
                             Math.min(vc.length, level.getVisibleCorridors().length));
        }

        // Task 6: Двери.
        if (obj.has("doors")) {
            for (JsonElement dEl : obj.getAsJsonArray("doors")) {
                JsonObject dObj = dEl.getAsJsonObject();
                Position dPos = deserializePosition(dObj.getAsJsonObject("position"));
                DoorColor dColor = DoorColor.valueOf(dObj.get("color").getAsString());
                Door door = new Door(dPos, dColor);
                if (dObj.has("open") && dObj.get("open").getAsBoolean()) {
                    door.unlock();
                }
                level.getDoors().add(door);
            }
        }

        // Task 6 fix: Соединения между комнатами.
        if (obj.has("roomConnections")) {
            for (JsonElement connEl : obj.getAsJsonArray("roomConnections")) {
                JsonArray pair = connEl.getAsJsonArray();
                level.addRoomConnection(pair.get(0).getAsInt(), pair.get(1).getAsInt());
            }
        }

        return level;
    }

    // ==================== СЕРИАЛИЗАЦИЯ ПРЕДМЕТОВ ====================

    private JsonObject serializeItem(Item item) {
        JsonObject obj = new JsonObject();
        obj.addProperty("itemType", item.getType().name());
        obj.addProperty("name", item.getName());
        if (item.getPosition() != null) {
            obj.add("position", serializePosition(item.getPosition()));
        }

        switch (item) {
            case Key k -> {
                // Task 6: ключ сериализуется с отдельным маркером "isKey".
                obj.addProperty("isKey", true);
                obj.addProperty("keyColor", k.getKeyColor().name());
            }
            case Treasure t -> obj.addProperty("value", t.getValue());
            case Food f -> obj.addProperty("toRegen", f.getToRegen());
            case Elixir e -> {
                obj.addProperty("stat", e.getStat().name());
                obj.addProperty("increase", e.getIncrease());
                obj.addProperty("duration", e.getDuration());
            }
            case Scroll s -> {
                obj.addProperty("stat", s.getStat().name());
                obj.addProperty("increase", s.getIncrease());
            }
            case Weapon w -> obj.addProperty("weaponStrength", w.getWeaponStrength());
            default -> {}
        }
        return obj;
    }

    private Item deserializeItem(JsonObject obj) {
        String typeName = obj.get("itemType").getAsString();
        String name = obj.get("name").getAsString();
        Position pos = obj.has("position") ? deserializePosition(obj.getAsJsonObject("position")) : null;

        // Task 6: Проверяем, не ключ ли это.
        if (obj.has("isKey") && obj.get("isKey").getAsBoolean()) {
            DoorColor keyColor = DoorColor.valueOf(obj.get("keyColor").getAsString());
            return new Key(pos, keyColor);
        }

        return switch (ItemType.valueOf(typeName)) {
            case TREASURE -> new Treasure(name, pos, obj.get("value").getAsInt());
            case FOOD -> new Food(name, pos, obj.get("toRegen").getAsInt());
            case ELIXIR -> new Elixir(name, pos,
                StatType.valueOf(obj.get("stat").getAsString()),
                obj.get("increase").getAsInt(),
                obj.get("duration").getAsInt());
            case SCROLL -> new Scroll(name, pos,
                StatType.valueOf(obj.get("stat").getAsString()),
                obj.get("increase").getAsInt());
            case WEAPON -> new Weapon(name, pos, obj.get("weaponStrength").getAsInt());
            // KEY обрабатывается выше через флаг isKey, сюда управление не дойдёт.
            // Ветка нужна для исчерпывающего (exhaustive) switch-выражения Java 21.
            case KEY -> new Key(pos, DoorColor.RED);
        };
    }

    // ==================== УТИЛИТЫ ====================

    private JsonObject serializePosition(Position pos) {
        JsonObject obj = new JsonObject();
        obj.addProperty("x", pos.x());
        obj.addProperty("y", pos.y());
        return obj;
    }

    private Position deserializePosition(JsonObject obj) {
        return new Position(obj.get("x").getAsInt(), obj.get("y").getAsInt());
    }

    /**
     * Записывает JSON в файл.
     */
    private void writeJson(Path path, JsonElement element) {
        try {
            Files.writeString(path, gson.toJson(element));
        } catch (IOException e) {
            System.err.println("Error writing to " + path + ": " + e.getMessage());
        }
    }

    /**
     * Читает JSON из файла.
     * JsonParser.parseString — парсит JSON-строку в дерево JsonElement.
     */
    private JsonObject readJson(Path path) {
        try {
            if (!Files.exists(path)) return null;
            String content = Files.readString(path);
            return JsonParser.parseString(content).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }
}
