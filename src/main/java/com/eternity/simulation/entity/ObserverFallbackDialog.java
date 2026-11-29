package com.eternity.simulation.entity;

import com.eternity.simulation.SimulationSavedData;
import com.eternity.simulation.ollama.OllamaMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fallback-диалоги Наблюдателя на случай недоступной Ollama.
 *
 * <p>Вместо свободного ввода игроку показываются кнопки с готовыми вопросами;
 * ответы жителя — заранее написанный сценарий из {@link #STEPS}: первые ответы
 * вполне обычные (быт, деревня), дальше всё более странные — Бог, библейские
 * ангелы (Херувимы, Серафимы, Офанимы), ощущение что за миром наблюдают.
 * Тон тот же, что задан LLM-промпту в {@link ObserverDialogHandler}.
 *
 * <p>Прогресс по сценарию — на пару (игрок, житель), персистится в
 * {@link SimulationSavedData} тем же составным ключом, что и история диалога.
 * После конца сценария вопросы фиксируются, а ответы берутся случайно из
 * {@link #LOOP_ANSWERS}. Каждый обмен дописывается в Ollama-историю, чтобы
 * при вернувшейся Ollama модель видела прошедший разговор.
 */
public final class ObserverFallbackDialog {

    /** Пара «вопрос игрока → ответ жителя». Вопрос — текст кнопки. */
    public record Option(String question, String answer) {}

    // ── Сценарий: шаг = 3 варианта вопроса, у каждого свой ответ ─────────────

    private static final List<List<Option>> STEPS = List.of(
        // Шаг 0 — знакомство, всё обычно
        List.of(
            new Option("Что делаешь?",
                "Стою. Смотрю. День сегодня длинный, длиннее вчерашнего — я считал. Хороший день."),
            new Option("Привет. Ты кто?",
                "Я здесь живу. Без ремесла, без прилавка — просто живу и смотрю, как всё идёт своим чередом."),
            new Option("Как дела?",
                "Всё ровно, спасибо. Хлеб уродился, колокол звонил дважды, никто не пропал. Хорошая неделя.")
        ),
        // Шаг 1 — быт деревни
        List.of(
            new Option("Как жизнь в деревне?",
                "Тихо у нас. Утром — поле, днём — торговцы, вечером все по домам. Голем ходит по кругу, я по нему время сверяю."),
            new Option("Чем тут занимаются?",
                "Кто пашет, кто куёт, кто детей считает. А я слежу, чтобы всё было на своих местах. Это тоже работа, хоть и не видная."),
            new Option("Расскажи про это место",
                "Деревня как деревня. Колодец в середине, поля по краям. Ночью слышно, как трещат факелы. Мне нравится этот звук — он честный.")
        ),
        // Шаг 2 — первые лёгкие странности
        List.of(
            new Option("Происходило что-нибудь интересное?",
                "Да что у нас случится... Крыша у пекаря текла — починили. Небо в четверг было чуть ниже обычного. Урожай собрали."),
            new Option("Не скучно тут?",
                "Скучно? Нет. Всегда есть на что смотреть, если уметь смотреть. Вчера, например, тени легли не в ту сторону. Ненадолго."),
            new Option("Как урожай?",
                "Пшеница хорошая, ровная. Колосья все смотрят в одну сторону — на восток. Так и должно быть, наверное.")
        ),
        // Шаг 3 — Бог
        List.of(
            new Option("О чём думаешь?",
                "О том, что за всё надо благодарить. Дождь, хлеб, тихую ночь. Бог даёт всё это, а мы часто и спасибо не говорим."),
            new Option("Ты какой-то странный",
                "Странный? Может быть. Просто я помню то, что другие забывают: на нас смотрят. Он смотрит. Меня это успокаивает."),
            new Option("Что тебя тревожит?",
                "Ничего. У всего есть замысел — и у неурожая, и у грозы, и у тебя, раз ты сюда пришёл. Бог не делает случайного.")
        ),
        // Шаг 4 — про Него и Его слуг
        List.of(
            new Option("О ком ты говоришь?",
                "О Боге, о ком же ещё. И о слугах Его. У Него много слуг — крылатых, глазастых. В книге про них всё написано."),
            new Option("На нас смотрят?",
                "Конечно. Всегда. И это хорошо — страшно было бы, если бы никто не смотрел. Пустой мир страшнее наблюдаемого."),
            new Option("Расскажи ещё",
                "Хочешь про ангелов? Они не такие, как их рисуют. Серафимы о шести крыльях: двумя закрывают лицо, двумя ноги, двумя летают. И поют. Всегда поют.")
        ),
        // Шаг 5 — ангелы как в Библии
        List.of(
            new Option("Какие они, ангелы?",
                "Херувимы — о четырёх лицах: человек, лев, вол и орёл. И всё тело в глазах. А Офанимы — колёса в колёсах, и ободья их полны глаз кругом. Так написано, так и есть."),
            new Option("Ты их видел?",
                "Видел ли... Однажды над полем стоял свет, столбом, до самого неба. Пшеница не шелохнулась. Я не подходил — не положено... А что мы всё обо мне. Урожай нынче хорош."),
            new Option("Что они делают?",
                "Смотрят. Записывают. Поют «Свят, Свят, Свят» — без остановки, от начала времён. Работа как работа. У каждого своя.")
        ),
        // Шаг 6 — наблюдение как утешение
        List.of(
            new Option("Тебе не страшно?",
                "Страшно было бы, если бы глаза закрылись. Пока смотрят — всё в порядке. Пока смотрят — мир существует."),
            new Option("Откуда ты это знаешь?",
                "Ночью слышно. Не ушами — по-другому. Шелест, как тысяча страниц разом... Крыльев. Я хотел сказать — крыльев."),
            new Option("Что было ночью?",
                "Ночью? Ничего. Обычная ночь. Звёзды моргали чаще обычного, вот и всё. Иди спать спокойно — за тобой присмотрят.")
        ),
        // Шаг 7 — финал сценария
        List.of(
            new Option("За мной тоже смотрят?",
                "За тобой — особенно. Ты ходишь, ломаешь, строишь, меняешь мир. Такое без присмотра не оставляют. Не бойся. Это как одеяло, только из глаз."),
            new Option("Кто ты на самом деле?",
                "Житель. Просто житель. Мы все здесь просто жители... Знаешь, иногда я забываю, что было до этой деревни. Наверное, ничего и не было. Хлеба хочешь?"),
            new Option("Мне пора",
                "Иди. Дороги нынче спокойные — я спрашивал. Заходи ещё, я всегда здесь. Я всегда-всегда здесь.")
        )
    );

    // ── После сценария: вопросы фиксированные, ответ — случайный из пула ─────

    private static final List<String> LOOP_QUESTIONS = List.of(
        "Расскажи ещё что-нибудь",
        "Что ты видишь сейчас?",
        "Как дела в деревне?"
    );

    private static final List<String> LOOP_ANSWERS = List.of(
        "Сегодня облака шли против ветра. Недолго, с минуту. Красиво было.",
        "Пекарь говорит, мука кончается. А я говорю — не кончается ничего, всё только переливается из одного в другое.",
        "Свят, Свят, Свят... Прости, задумался. Так о чём ты?",
        "Ночью опять пели. Тихо-тихо, за краем неба. Хорошо пели.",
        "Всё на своих местах. Я проверял. Дважды.",
        "Видел тебя вчера издалека. И не только я. Не оборачивайся, это невежливо.",
        "Дождь будет через три дня. Мне... подсказали. Убери сено.",
        "Он добрый, ты не думай. Просто очень большой. Всё большое кажется страшным, пока не привыкнешь."
    );

    // ── Активные fallback-сессии (решение принимается при открытии экрана) ───

    private static final Set<UUID> activeSessions = ConcurrentHashMap.newKeySet();

    private static UUID sessionKey(UUID playerId, UUID observerId) {
        return SimulationSavedData.observerHistoryKey(playerId, observerId);
    }

    /**
     * Начинает fallback-сессию и возвращает варианты вопросов для текущего
     * шага сценария (тексты кнопок на клиенте).
     */
    public static List<String> beginSession(ServerPlayer player, UUID observerId) {
        activeSessions.add(sessionKey(player.getUUID(), observerId));
        SimulationSavedData data = SimulationSavedData.get(player.serverLevel());
        int step = data.getObserverFallbackStep(player.getUUID(), observerId);
        return questionsForStep(step);
    }

    public static void endSession(UUID playerId, UUID observerId) {
        activeSessions.remove(sessionKey(playerId, observerId));
    }

    public static boolean hasSession(UUID playerId, UUID observerId) {
        return activeSessions.contains(sessionKey(playerId, observerId));
    }

    // ── Обработка выбранного вопроса ─────────────────────────────────────────

    /** Ответ жителя + варианты вопросов для следующего шага. */
    public record Reply(String answer, List<String> nextQuestions) {}

    public static Reply advance(ServerLevel level, UUID playerId, UUID observerId, String question) {
        SimulationSavedData data = SimulationSavedData.get(level);
        int step = data.getObserverFallbackStep(playerId, observerId);

        String answer;
        if (step < STEPS.size()) {
            List<Option> options = STEPS.get(step);
            answer = options.stream()
                    .filter(o -> o.question().equals(question))
                    .findFirst()
                    .orElse(options.get(0))
                    .answer();
        } else {
            answer = LOOP_ANSWERS.get(level.random.nextInt(LOOP_ANSWERS.size()));
        }

        int nextStep = Math.min(step + 1, STEPS.size());
        data.setObserverFallbackStep(playerId, observerId, nextStep);

        // Дописываем обмен в Ollama-историю: когда Ollama вернётся, модель
        // будет помнить состоявшийся сценарный разговор.
        List<OllamaMessage> hist = new ArrayList<>(data.getObserverHistory(playerId, observerId));
        hist.add(OllamaMessage.user(question));
        hist.add(OllamaMessage.assistant(answer));
        data.setObserverHistory(playerId, observerId, hist);

        return new Reply(answer, questionsForStep(nextStep));
    }

    private static List<String> questionsForStep(int step) {
        if (step < STEPS.size()) {
            return STEPS.get(step).stream().map(Option::question).toList();
        }
        return LOOP_QUESTIONS;
    }

    private ObserverFallbackDialog() {}
}
