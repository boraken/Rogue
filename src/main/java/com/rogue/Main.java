package com.rogue;

import com.rogue.data.JsonGameRepository;
import com.rogue.domain.GameSession;
import com.rogue.domain.repository.GameRepository;
import com.rogue.presentation.GamePresenter;
import com.rogue.presentation.GameView;

import java.io.IOException;
import java.util.Locale;

public class Main {

    /**
     * public static void main(String[] args) — стандартная точка входа в Java.
     *   - public: метод доступен JVM для вызова извне.
     *   - static: метод принадлежит классу, а не объекту (вызывается без new Main()).
     *   - void: метод ничего не возвращает.
     *   - String[] args: аргументы командной строки (не используются в игре).
     */
    public static void main(String[] args) {
        // 1. Data-слой: репозиторий, сохраняющий данные в папку "data".
        GameRepository repository = new JsonGameRepository("data");

        // 2. Domain-слой: игровая сессия (вся бизнес-логика).
        GameSession session = new GameSession();

        // 3. Presenter: связывает Domain и View (паттерн MVP).
        GamePresenter presenter = new GamePresenter(session, repository);

        // 4. View: Lanterna-интерфейс.
        GameView view = new GameView(presenter);

        try {
            view.run();
        } catch (IOException e) {
            System.err.println("Ошибка терминала: " + e.getMessage());
        }
    }
}
