package com.rogue.domain;

import com.rogue.domain.entities.*;

import java.util.Arrays;

import static com.rogue.domain.GameConstants.*;

/**
 * Движок псевдо-3D рендеринга методом Ray Casting.
 * Для каждого столбца экрана:
 *   1. Из позиции игрока пускается луч (ray) под определённым углом.
 *   2. Луч шагает (step) вперёд мелкими приращениями.
 *   3. На каждом шаге проверяется, попал ли луч в стену,
 *      а также, встретился ли предмет или враг.
 *   4. Вычисление расстояние - суммированием шагов до попадания.
 *   5. Чем ближе — тем выше вертикальная полоска на экране.
 * Для отрисовки строим булевую сетку стен wallMap по принципу
 * всё, что не внутри комнаты/коридора и закрытая дверь - стена.
 */
public class RayCaster3D {
    /** Символ ближней стены. */
    private static final char NEAR_WALL = '░';
    /** Символ средней стены. */
    private static final char MEDIUM_WALL = '▓';
    /** Символ дальней стены. */
    private static final char FAR_WALL = '▒';
    /** Символ самой дальней стены. */
    private static final char FURTHEST_WALL = '▒';

    /** Символ ближнего пола. */
    private static final char NEAR_FLOOR = '#';
    /** Символ среднего пола. */
    private static final char MEDIUM_FLOOR = 'X';
    /** Символ дальнего пола. */
    private static final char FAR_FLOOR = '~';
    /** Символ самого дальнего пола. */
    private static final char FURTHEST_FLOOR = '-';

    /** Пробел (пустота: потолок, пол за пределами видимости). */
    private static final char SPACE = ' ';

    /**
     * Карта стен уровня: true = стена, false = проходимая клетка.
     * Строится из данных Level (комнаты, коридоры, двери).
     */
    private boolean[][] wallMap;

    /**
     * Буфер глубины depthBuffe — расстояние до стены для каждого столбца экрана.
     * Если расстояние до спрайта меньше, чем depthBuffer[col], — спрайт ближе стены и его нужно рисовать.
     * Если больше — стена закрывает спрайт, пропускаем.
     * Сначала рисуем стены (заполняя depth buffer), потом спрайты с проверкой.
     * Заполняется в render(), используется в renderSprites().
     */
    private float[] depthBuffer;

    /**
     * Карта цветов дверей: для каждой клетки карты хранит цветовой индекс двери.
     * -1 = обычная стена (не дверь).
     * 0..5 = индекс цвета в SpriteData.
     * Заполняется в buildWallMap(), читается в render().
     */
    private int[][] doorColorMap;

    /**
     * Цвет стены для каждого столбца экрана.
     * -1 = обычная стена, >=0 = индекс цвета двери.
     * Заполняется в render(), читается в GameView при выводе 3D-сцены.
     */
    private int[] wallColorPerColumn;

    /**
     * SpriteData — данные одного спрайта для 3D-проецирования.
     * Содержит всё необходимое для отрисовки сущности в 3D-виде:
     *   - mapX, mapY — позиция на карте (целочисленная)
     *   - symbol — символ для отображения ('z', 'v', '$', и т.д.)
     *   - colorIndex — индекс цвета (0=white, 1=green, 2=red, 3=yellow, 4=cyan, 5=blue)
     */
    public record SpriteData(int mapX, int mapY, char symbol, int colorIndex) {}

    /**
     * Строит булеву карту стен из объектов Level:
     *   1. Инициализируем всю карту как «стена».
     *   2. Помечаем внутренности комнат как «не стена».
     *   3. Помечаем внутренности коридоров как «не стена».
     *   4. Помечаем запертые двери обратно как «стена».
     *
     * @param level текущий уровень подземелья
     */
    public void buildWallMap(Level level) {
        int w = GameConstants.MAP_WIDTH;
        int h = GameConstants.MAP_HEIGHT;
        wallMap = new boolean[h][w];

        // Карта цветов дверей: -1 = не дверь.
        doorColorMap = new int[h][w];
        for (int y = 0; y < h; y++) {
            java.util.Arrays.fill(doorColorMap[y], -1);
        }

        // Шаг 1: всё — стена.
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                wallMap[y][x] = true;
            }
        }

        // Шаг 2: внутренности комнат — проходимы.
        // containsInside пропускает стены (периметр): x+1..x+w-2, y+1..y+h-2.
        for (Room room : level.getRooms()) {
            if (room == null) continue;
            for (int y = room.getY() + 1; y < room.getY() + room.getHeight() - 1; y++) {
                for (int x = room.getX() + 1; x < room.getX() + room.getWidth() - 1; x++) {
                    if (y >= 0 && y < h && x >= 0 && x < w) {
                        wallMap[y][x] = false;
                    }
                }
            }
        }

        // Шаг 3: внутренности коридоров — проходимы.
        for (Corridor cor : level.getCorridors()) {
            for (int y = cor.getY() + 1; y < cor.getY() + cor.getHeight() - 1; y++) {
                for (int x = cor.getX() + 1; x < cor.getX() + cor.getWidth() - 1; x++) {
                    if (y >= 0 && y < h && x >= 0 && x < w) {
                        wallMap[y][x] = false;
                    }
                }
            }
        }

        // Шаг 4: запертые двери блокируют путь (как стены для лучей).
        // Дополнительно записываем цветовой индекс двери в doorColorMap.
        for (Door door : level.getDoors()) {
            if (!door.isOpen()) {
                Position p = door.getPosition();
                if (p.y() >= 0 && p.y() < h && p.x() >= 0 && p.x() < w) {
                    wallMap[p.y()][p.x()] = true;
                    doorColorMap[p.y()][p.x()] = doorColorToIndex(door.getColor());
                }
            }
        }
    }

    /**
     * Выполняет полный рендеринг 3D-сцены в символьный буфер.
     * Для каждого столбца экрана (от 0 до screenWidth-1):
     *   1. Вычисляется угол луча (от левого края FOV до правого).
     *   2. Луч трассируется (cast) до столкновения со стеной.
     *   3. По расстоянию определяется высота стены на экране.
     *   4. Столбец заполняется: потолок → стена → пол.
     *
     * @param playerX   X-координата игрока на карте
     * @param playerY   Y-координата игрока на карте
     * @param viewAngle текущий угол обзора в радианах, 0 = «юг»
     * @param screenW   ширина экранного буфера
     * @param screenH   высота экранного буфера
     * @return массив символов [screenH][screenW] — итоговый кадр 3D-вида
     */
    public char[][] render(int playerX, int playerY, float viewAngle,
                           int screenW, int screenH) {
        // Создаём буфер экрана, заполненный пробелами.
        char[][] screen = new char[screenH][screenW];
        for (int y = 0; y < screenH; y++) {
            for (int x = 0; x < screenW; x++) {
                screen[y][x] = SPACE;
            }
        }

        if (wallMap == null) return screen;

        depthBuffer = new float[screenW];

        // Инициализируем массив цветов стен -1 = обычная стена.
        wallColorPerColumn = new int[screenW];
        Arrays.fill(wallColorPerColumn, -1);

        // Позиция выхода луча из центра клетки игрока
        float px = playerX + 0.5f;
        float py = playerY + 0.5f;

        float fov = GameConstants.FOV_3D;
        float viewDist = FOR3D_VIEW_MAX_DISTANCE;


        // Угол луча: rayAngle = viewAngle + FOV/2 - (x / screenW) * FOV
        // Левый край экрана (x=0) соответствует viewAngle + FOV/2 (левый край поля зрения)
        // Правый край экрана (x=screenW-1) соответствует viewAngle - FOV/2 (правый край поля зрения)
        for (int col = 0; col < screenW; col++) {
            // Угол текущего луча
            float rayAngle = (viewAngle + fov / 2.0f) - ((float) col / (float) screenW) * fov;

            float sinA = (float) Math.sin(rayAngle);
            float cosA = (float) Math.cos(rayAngle);

            float distance = 0.0f;
            boolean hitWall = false;
            boolean hitSeparator = false;

            while (!hitWall && distance < FOR3D_VIEW_MAX_DISTANCE) {
                distance += GameConstants.RAY_STEP_3D;

                int testX = (int) (px + sinA * distance);  // sin → X-компонента конца луча (горизонтальное смещение)
                int testY = (int) (py + cosA * distance);  // cos → Y-компонента конца луча (вертикальное смещение)

                // Проверяем границы карты
                if (testX < 0 || testX >= MAP_WIDTH
                        || testY < 0 || testY >= MAP_HEIGHT) {
                    hitWall = true;
                    distance = FOR3D_VIEW_MAX_DISTANCE; // За границей = максимальная дальность.
                } else if (wallMap[testY][testX]) {
                    // Попадание в стену
                    hitWall = true;

                    // Если стена — запертая дверь, запоминаем её цвет для этого столбца.
                    if (doorColorMap != null && doorColorMap[testY][testX] >= 0) {
                        wallColorPerColumn[col] = doorColorMap[testY][testX];
                    }
                }
            }

            // Отрисовка столбца экрана: wallHeight = screenH / distance
            int wallTop = (int) ((screenH / 2.0) - screenH / distance); // верхняя граница стены на экране
            int wallBottom = screenH - wallTop;         // wallBottom — нижняя граница (зеркально относительно центра)

            // Выбираем символ стены по расстоянию (ближе = ярче).
            char wallChar = selectWallChar(distance, FOR3D_VIEW_MAX_DISTANCE, hitSeparator);

            // Расстояние до стены используется в renderSprites() для проверки перекрытия луча предметом или врагом
            depthBuffer[col] = distance;

            drawColumn(screen, col, screenH, wallTop, wallBottom, wallChar);
        }

        return screen;
    }

    /**
     * Для выбора символа стены по расстоянию до неё:
     * чем ближе стена — тем «плотнее» символ.
     *
     * @param distance расстояние от игрока до стены
     * @param viewDist максимальная дальность видимости
     * @param isSeparator true, если луч попал в ребро блока
     * @return символ для отрисовки
     */
    private char selectWallChar(float distance, float viewDist, boolean isSeparator) {
        char wallChar;

        if (distance <= viewDist / GameConstants.WALL_NEAR_DIV) {
            wallChar = NEAR_WALL;       // очень близко
        } else if (distance < viewDist / GameConstants.WALL_MEDIUM_DIV) {
            wallChar = MEDIUM_WALL;     // средне
        } else if (distance < viewDist / GameConstants.WALL_FAR_DIV) {
            wallChar = FAR_WALL;        // далеко
        } else if (distance < viewDist) {
            wallChar = FURTHEST_WALL;   // на пределе видимости
        } else {
            wallChar = NEAR_WALL;           // за пределами видимости
        }

        return wallChar;
    }

    /**
     * Для заполнения одного столбца экранного буфера сверху вниз:
     *   [0 .. wallTop]            — потолок (пробелы)
     *   [wallTop+1 .. wallBottom] — стена (wallChar)
     *   [wallBottom+1 .. screenH] — пол (градиент яркости)
     * Градиент яркости пола в диапазоне от 0.0 (горизонт) до 1.0 (под ногами) -
     * доля расстояния от горизонта до низа экрана:
     * gradient = (y - screenH/2) / (screenH/2)
     * Чем дальше точка от горизонта (центра экрана), тем «ближе» она к игроку и ярче символ
     *
     * @param screen    буфер экрана [screenH][screenW]
     * @param col       индекс столбца (x-координата)
     * @param screenH   высота экрана
     * @param wallTop   верхняя граница стены
     * @param wallBottom нижняя граница стены
     * @param wallChar  символ стены
     */
    private void drawColumn(char[][] screen, int col, int screenH,
                            int wallTop, int wallBottom, char wallChar) {
        for (int y = 0; y < screenH; y++) {
            if (y <= wallTop) {
                // Потолок
                screen[y][col] = SPACE;
            } else if (y <= wallBottom) {
                // Стена
                screen[y][col] = wallChar;
            } else {
                // Пол
                float gradient = ((float) y - screenH / 2.0f) / (screenH / 2.0f);

                char floorChar = getFloorChar(gradient);

                screen[y][col] = floorChar;
            }
        }
    }

    private static char getFloorChar(float gradient) {
        char floorChar;
        if (gradient > GameConstants.FLOOR_NEAR_3D) {
            floorChar = NEAR_FLOOR;         // '#' — прямо под ногами
        } else if (gradient > GameConstants.FLOOR_MEDIUM_3D) {
            floorChar = MEDIUM_FLOOR;       // 'X'
        } else if (gradient > GameConstants.FLOOR_FAR_3D) {
            floorChar = FAR_FLOOR;          // '~'
        } else if (gradient > GameConstants.FLOOR_FURTHEST_3D) {
            floorChar = FURTHEST_FLOOR;     // '-'
        } else {
            floorChar = SPACE;              // за горизонтом
        }
        return floorChar;
    }

    /**
     * Возвращает массив цветов стен для каждого столбца экрана.
     * -1 = обычная стена, >=0 = индекс цвета запертой двери.
     */
    public int[] getWallColorPerColumn() {
        return wallColorPerColumn;
    }

    /**
     * Преобразует DoorColor в числовой индекс цвета.
     * Соглашение: 0=WHITE, 1=GREEN, 2=RED, 3=YELLOW, 4=CYAN, 5=BLUE.
     */
    private static int doorColorToIndex(DoorColor color) {
        return switch (color) {
            case RED -> 2;
            case BLUE -> 5;
            case GREEN -> 1;
            case YELLOW -> 3;
        };
    }

    /**
     * Рисует спрайты (врагов, предметы, проходы) в 3D-буфере:
     *     1. Вычисляем вектор от игрока до спрайта.
     *     2. Через atan2 находим угол к спрайту.
     *     3. Вычисляем относительный угол (спрайт vs. направление взгляда).
     *     4. Если угол вне FOV — спрайт не виден, пропускаем.
     *     5. Маппим угол на столбец экрана (screenCol).
     *     6. Вычисляем расстояние → определяем размер спрайта на экране.
     *     7. Проверяем depth buffer: если спрайт ближе стены — рисуем.
     * Т.к. спрайтом является одиночный символ (1x1 клетка), рисуем его в 1–3 столбцах
     * и нескольких строках от пола.
     * Метод модифицирует переданный буфер screen, помещая символы спрайтов
     * поверх уже нарисованных стен/пола.
     * Возвращает массив цветовых индексов для каждой ячейки экрана:
     *   -1 = нет спрайта (стена/пол/потолок)
     *   0..N = индекс цвета спрайта (для GameView, чтобы назначить TextColor)
     *
     * @param screen     символьный буфер (уже заполненный стенами/полом)
     * @param playerX    X-координата игрока
     * @param playerY    Y-координата игрока
     * @param viewAngle  угол обзора камеры
     * @param screenW    ширина экрана
     * @param screenH    высота экрана
     * @param sprites    список спрайтов для отрисовки
     * @return 2D-массив цветовых индексов [screenH][screenW] (-1 = нет спрайта)
     */
    public int[][] renderSprites(char[][] screen, int playerX, int playerY,
                                 float viewAngle, int screenW, int screenH,
                                 java.util.List<SpriteData> sprites) {

        // Массив цветов: -1 = нет спрайта (рисуется цветом стены/пола).
        int[][] colorMap = new int[screenH][screenW];
        for (int y = 0; y < screenH; y++) {
            java.util.Arrays.fill(colorMap[y], -1);
        }

        if (depthBuffer == null || sprites == null || sprites.isEmpty()) {
            return colorMap;
        }

        float px = playerX + 0.5f;
        float py = playerY + 0.5f;
        float fov = GameConstants.FOV_3D;

        // Сортируем спрайты по расстоянию - сначала дальние
        sprites.sort((a, b) -> {
            float da = (a.mapX() + 0.5f - px) * (a.mapX() + 0.5f - px)
                    + (a.mapY() + 0.5f - py) * (a.mapY() + 0.5f - py);
            float db = (b.mapX() + 0.5f - px) * (b.mapX() + 0.5f - px)
                    + (b.mapY() + 0.5f - py) * (b.mapY() + 0.5f - py);
            return Float.compare(db, da); // дальние первые
        });

        for (SpriteData sprite : sprites) {
            // Вектор от игрока до спрайта
            float dx = sprite.mapX() + 0.5f - px;
            float dy = sprite.mapY() + 0.5f - py;

            // Расстояние до спрайта (евклидово)
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            if (dist < 0.3f || dist > FOR3D_VIEW_MAX_DISTANCE) continue;

            // Угол к спрайту atan2(dx, dy) от оси Y
            float spriteAngle = (float) Math.atan2(dx, dy);

            // Относительный угол, разница между углом к спрайту и взглядом
            float relAngle = spriteAngle - viewAngle;

            // Нормализация в диапазон [-π, +π]
            while (relAngle > Math.PI) relAngle -= 2 * (float) Math.PI;
            while (relAngle < -Math.PI) relAngle += 2 * (float) Math.PI;

            // Добавляем небольшой запас (0.5 / dist) для спрайтов на краю FOV,
            // чтобы они не «обрезались» резко.
            float halfFov = fov / 2.0f;
            if (relAngle < -halfFov - 0.1f || relAngle > halfFov + 0.1f) continue;

            // Проекция на экран
            // relAngle = +halfFov → col = 0 (левый край)
            // relAngle = -halfFov → col = screenW (правый край)
            // Формула: col = (halfFov - relAngle) / fov * screenW
            int screenCol = (int) ((halfFov - relAngle) / fov * screenW);

            // Размер спрайта на экране обратно пропорционален расстоянию
            int spriteHeight = (int) (screenH / dist);
            if (spriteHeight < 1) spriteHeight = 1;
            // Ограничиваем максимальный размер
            if (spriteHeight > screenH) spriteHeight = screenH;

            // Ширина спрайта пропорциональна высоте.
            // Для одного символа достаточно 1–3 столбца
            int spriteWidth = Math.max(1, spriteHeight / 3);
            // Ограничиваем разумными пределами.
            if (spriteWidth > 8) spriteWidth = 8;

            // Центр спрайта на экране
            int drawStartCol = screenCol - spriteWidth / 2;
            int drawEndCol = screenCol + spriteWidth / 2;

            int drawEndRow   = (int)(screenH / 2.0 + screenH / dist);  // низ = линия пола на этом расстоянии
            int drawStartRow = drawEndRow - spriteHeight;

            // Clamp (ограничение) границ экрана
            if (drawStartCol < 0) drawStartCol = 0;
            if (drawEndCol >= screenW) drawEndCol = screenW - 1;
            if (drawStartRow < 0) drawStartRow = 0;
            if (drawEndRow >= screenH) drawEndRow = screenH - 1;

            // Отрисовка спрайта, если расстояние dist < depthBuffer[col],
            // т.е. если спрайт перед стеной - рисуем.
            for (int col = drawStartCol; col <= drawEndCol; col++) {
                if (col < 0 || col >= screenW) continue;
                if (dist >= depthBuffer[col]) continue; // Стена ближе — спрайт скрыт.

                // Рисуем символ спрайта в вертикальном центре.
                // Для мелких спрайтов — одна строка (один символ).
                // Для крупных — несколько строк (заполняем символом спрайта).
                for (int row = drawStartRow; row <= drawEndRow; row++) {
                    if (row >= 0 && row < screenH) {
                        screen[row][col] = sprite.symbol();
                        colorMap[row][col] = sprite.colorIndex();
                    }
                }
            }
        }

        return colorMap;
    }

    /**
     * Для преобразования угла обзора (float) в дискретное направление (Direction).
     * В 3D-режиме управление WASD отличается:
     *   W — движение ВПЕРЁД (в направлении взгляда)
     *   S — движение НАЗАД (спиной, без поворота камеры)
     * Метод определяет, какое из 4 кардинальных направлений ближе всего к текущему углу обзора.
     * Координатная система:
     *   sin(angle): X-компонента, горизонтальное смещение
     *   cos(angle): Y-компонента, вертикальное смещение
     *   angle = 0: sin=0, cos=1, т.е. движение в +Y (DOWN / юг)
     *   angle = π/2: sin=1, cos=0, т.е. движение в +X (RIGHT / восток)
     *
     * @param viewAngle текущий угол обзора (радианы)
     * @return ближайшее кардинальное направление
     */
    public static Direction angleToDirection(float viewAngle) {
        float dx = (float) Math.sin(viewAngle);
        float dy = (float) Math.cos(viewAngle);

        // Сравниваем абсолютные значения компонент:
        if (Math.abs(dx) > Math.abs(dy)) {
            return dx > 0 ? Direction.RIGHT : Direction.LEFT;
        } else {
            return dy > 0 ? Direction.DOWN : Direction.UP;
        }
    }

    /**
     * Возвращает направление, противоположное текущему углу обзора.
     * Используется для движения назад (клавиша S в 3D-режиме).
     * «Назад» = «вперёд» повёрнутый на 180° (π радиан).
     *
     * @param viewAngle текущий угол обзора
     * @return направление «назад»
     */
    public static Direction angleToBackwardDirection(float viewAngle) {
        return angleToDirection(viewAngle + (float) Math.PI);
    }
}
