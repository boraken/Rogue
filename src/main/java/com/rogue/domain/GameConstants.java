package com.rogue.domain;

/**
 * GameConstants — класс, содержащий константы игры.
 *     final class — класс, от которого нельзя наследоваться.
 *     private конструктор — запрещает создание экземпляров (utility-класс).
 *     static final — поля-константы, доступные без создания объекта.
 */
public final class GameConstants {
    private GameConstants() {}

    // ==================== ПАРАМЕТРЫ УРОВНЯ ====================
    /** Количество уровней подземелья (21, как в оригинальном Rogue 1980). */
    public static final int TOTAL_LEVELS = 21;

    /** Количество комнат в ширину сетки (3×3 = 9 комнат на уровень). */
    public static final int ROOMS_IN_WIDTH = 3;
    /** Количество комнат в высоту сетки. */
    public static final int ROOMS_IN_HEIGHT = 3;
    /** Общее число комнат на одном уровне. */
    public static final int ROOMS_PER_LEVEL = ROOMS_IN_WIDTH * ROOMS_IN_HEIGHT;

    // ==================== РАЗМЕРЫ КАРТЫ И РЕГИОНОВ ====================
    /** Ширина одного региона (секции) карты в символах. */
    public static final int REGION_WIDTH = 27;
    /** Высота одного региона. */
    public static final int REGION_HEIGHT = 7;


    /** Полная ширина карты = 3 региона по 27 = 81 символ. */
    public static final int MAP_WIDTH = ROOMS_IN_WIDTH * REGION_WIDTH;
    /** Полная высота карты = 3 региона по 7 = 21 строк. */
    public static final int MAP_HEIGHT = ROOMS_IN_HEIGHT * REGION_HEIGHT;


    /** Минимальная ширина комнаты. */
    public static final int MIN_ROOM_WIDTH = 4;
    /** Максимальная ширина комнаты (на 2 меньше региона для стен). */
    public static final int MAX_ROOM_WIDTH = REGION_WIDTH - 2;
    /** Минимальная высота комнаты. */
    public static final int MIN_ROOM_HEIGHT = 4;
    /** Максимальная высота комнаты. */
    public static final int MAX_ROOM_HEIGHT = REGION_HEIGHT - 2;


    /** Максимальное число частей коридора (прямой или с изгибом — до 3 сегментов). */
    public static final int MAX_PASSAGE_PARTS = 3;
    /** Максимальное число сегментов коридоров на уровне. */
    public static final int MAX_PASSAGES = (ROOMS_PER_LEVEL - 1) * MAX_PASSAGE_PARTS;


    // ==================== ПАРАМЕТРЫ ИГРОКА ====================
    /** Начальное здоровье игрока. */
    public static final double INITIAL_PLAYER_HEALTH = 30000.0;
    /** Начальная ловкость. */
    public static final int INITIAL_PLAYER_AGILITY = 70;
    /** Начальная сила. */
    public static final int INITIAL_PLAYER_STRENGTH = 70;
    /** Начальный максимум здоровья (лимит восстановления едой). */
    public static final int INITIAL_PLAYER_MAX_HEALTH = 30000;

    // ==================== ПАРАМЕТРЫ ПРЕДМЕТОВ ====================
    /** Максимум предметов одного типа в рюкзаке. */
    public static final int MAX_ITEMS_PER_TYPE = 9;
    /** Максимум расходников одного типа в одной комнате. */
    public static final int MAX_CONSUMABLES_PER_ROOM = 3;
    /** Количество типов расходников (еда, эликсиры, свитки, оружие). */
    public static final int CONSUMABLE_TYPES_COUNT = 4;

    // ==================== ПРОЦЕНТЫ ГЕНЕРАЦИИ ПРЕДМЕТОВ ====================
    /** Максимальный % здоровья, восстанавливаемый едой. */
    public static final int MAX_FOOD_REGEN_PERCENT = 20;
    /** Максимальный % увеличения ловкости от эликсира. */
    public static final int MAX_AGILITY_INCREASE_PERCENT = 10;
    /** Максимальный % увеличения силы от эликсира. */
    public static final int MAX_STRENGTH_INCREASE_PERCENT = 10;

    /** Минимальная длительность эликсира (в ходах, т.к. пошаговая игра). */
    public static final int MIN_ELIXIR_DURATION = 15;
    /** Максимальная длительность эликсира. */
    public static final int MAX_ELIXIR_DURATION = 30;

    /** Минимальная сила оружия. */
    public static final int MIN_WEAPON_STRENGTH = 30;
    /** Максимальная сила оружия. */
    public static final int MAX_WEAPON_STRENGTH = 50;

    // ==================== ПАРАМЕТРЫ МОНСТРОВ ====================
    /** Максимум монстров в одной комнате. */
    public static final int MAX_MONSTERS_PER_ROOM = 2;

    /** Радиус враждебности LOW (в клетках Манхэттенского расстояния). */
    public static final int LOW_HOSTILITY_RADIUS = 2;
    /** Радиус враждебности AVERAGE. */
    public static final int AVERAGE_HOSTILITY_RADIUS = 4;
    /** Радиус враждебности HIGH. */
    public static final int HIGH_HOSTILITY_RADIUS = 6;

    // ==================== ПАРАМЕТРЫ БОЕВОЙ СИСТЕМЫ ====================
    /** Базовый шанс попадания (%). */
    public static final int INITIAL_HIT_CHANCE = 70;
    /** Стандартная ловкость для формулы. */
    public static final int STANDARD_AGILITY = 50;
    /** Множитель ловкости в формуле шанса попадания. */
    public static final double AGILITY_FACTOR = 0.3;
    /** Базовый урон. */
    public static final double INITIAL_DAMAGE = 30.0;
    /** Стандартная сила для формулы. */
    public static final int STANDARD_STRENGTH = 50;
    /** Множитель силы в формуле урона. */
    public static final double STRENGTH_FACTOR = 0.3;
    /** Дополнение к силе при расчёте урона с оружием. */
    public static final int STRENGTH_ADDITION = 65;
    /** Шанс усыпления Змей-магом (%). */
    public static final int SLEEP_CHANCE = 15;
    /** Делитель макс. здоровья для урона вампира. */
    public static final int MAX_HP_PART = 10;

    // ==================== КОЭФФИЦИЕНТЫ ЛУТА ====================
    /** Множитель ловкости при расчёте лута. */
    public static final double LOOT_AGILITY_FACTOR = 0.2;
    /** Множитель здоровья при расчёте лута. */
    public static final double LOOT_HP_FACTOR = 0.5;
    /** Множитель силы при расчёте лута. */
    public static final double LOOT_STRENGTH_FACTOR = 0.5;

    // ==================== СЛОЖНОСТЬ ====================
    /** Каждые N уровней сложность повышается (больше монстров, меньше предметов). */
    public static final int LEVEL_DIFFICULTY_STEP = 10;
    /** Процент увеличения характеристик монстров за уровень. */
    public static final int MONSTER_DIFFICULTY_PERCENT = 2;

    // ==================== ШАГИ ОГРА ====================
    /** Огр двигается на 2 клетки за раз. */
    public static final int OGRE_STEP = 2;

    // ==================== ШАНС НЕВИДИМОСТИ ПРИЗРАКА ====================
    /** Шанс, что призрак невидим (%). */
    public static final int GHOST_INVISIBLE_CHANCE = 80;

    // ==================== ДВЕРИ И КЛЮЧИ (Task 6) ====================
    /** Количество цветов ключей. */
    public static final int KEY_COLORS_COUNT = 4;

    // ==================== СКОРБОРД ====================
    /** Максимальное число записей в таблице рекордов. */
    public static final int MAX_SCOREBOARD_SIZE = 20;

    // ==================== 3D-РЕНДЕРИНГ ====================
    /**
     * Дальность видимости в 3D-режиме (в клетках карты).
     * Луч перестаёт идти после этого расстояния — дальше «темнота».
     */
    public static final float FOR3D_VIEW_MAX_DISTANCE = 30.0f;

    /**
     * Поле зрения (Field Of View) — угол обзора камеры в радианах.
     * PI / 3.5 ≈ 51° — стандартное значение для псевдо-3D roguelike.
     * Узкий FOV = «приближённый» вид, широкий = «рыбий глаз».
     */
    public static final float FOV_3D = (float)(Math.PI / 3.5);

    /**
     * Шаг луча при ray casting (в единицах карты).
     * Меньший шаг = точнее попадание, но медленнее.
     * 0.1 — баланс между точностью и производительностью.
     */
    public static final float RAY_STEP_3D = 0.1f;

    /**
     * Шаг поворота камеры (в радианах) при нажатии A/D.
     * PI / 2 = 90° — один поворот за 4 нажатия = полный оборот (360°).
     */
    public static final float TURN_STEP_3D = (float)(Math.PI / 2.0);

    /**
     * Порог для определения «текстурного разделителя» — ребра стенового блока.
     * Если луч попадает близко к углу клетки, рисуется более тёмный символ,
     * создавая иллюзию кирпичной кладки.
     */
    public static final float SEPARATOR_EPS_3D = 0.005f;

    // ── Пороговые делители расстояния для выбора символа стены ──
    //
    // Расстояние до стены делится на viewDistance, результат сравнивается:
    //   distance <= viewDist / NEAR_DIV → ближняя стена (█)
    //   distance <  viewDist / MED_DIV  → средняя стена (▓)
    //   и т.д.
    public static final float WALL_NEAR_DIV = 6.0f;
    public static final float WALL_MEDIUM_DIV = 3.0f;
    public static final float WALL_FAR_DIV = 1.5f;

    // ── Пороги градиента пола ──
    //
    // Ниже стены рисуется «пол». Его яркость зависит от того,
    // насколько далеко точка от центра экрана (gradient от 0 до 1):
    //   gradient > FLOOR_NEAR   → '#' (близкий пол)
    //   gradient > FLOOR_MEDIUM → 'X'
    //   gradient > FLOOR_FAR    → '~'
    //   gradient > FLOOR_FURTHEST → '-'
    //   иначе → пустота (пробел)
    public static final float FLOOR_NEAR_3D = 0.9f;
    public static final float FLOOR_MEDIUM_3D = 0.75f;
    public static final float FLOOR_FAR_3D = 0.5f;
    public static final float FLOOR_FURTHEST_3D = 0.25f;

    // ── Размер миникарты (2D-превью в 3D-режиме) ──
    //
    // Миникарта = 1/4 от полной карты, по спеке.
    // Отображается в правом верхнем углу экрана.
    public static final int MINIMAP_WIDTH = MAP_WIDTH / 4;
    public static final int MINIMAP_HEIGHT = MAP_HEIGHT / 4;
}
