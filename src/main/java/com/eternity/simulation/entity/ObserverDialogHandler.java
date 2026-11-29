package com.eternity.simulation.entity;

import com.eternity.simulation.SimulationSavedData;
import com.eternity.simulation.network.NetworkHandler;
import com.eternity.simulation.network.ObserverResponsePacket;
import com.eternity.simulation.ollama.OllamaClient;
import com.eternity.simulation.ollama.OllamaMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Серверная логика диалогов с Наблюдателем.
 * <p>
 * Хранит только состояние "в ожидании" — история диалогов лежит в {@link SimulationSavedData}.
 */
public class ObserverDialogHandler {

    public static final ObserverDialogHandler INSTANCE = new ObserverDialogHandler();
    private static final Logger LOGGER = LogManager.getLogger();

    // Максимальная длина истории (system + N сообщений)
    private static final int MAX_HISTORY = 41; // system + 20 пар user/assistant

    private final OllamaClient client = new OllamaClient();

    /** Игроки, чьё сообщение уже обрабатывается — блокируем повторную отправку. */
    private final Set<UUID> pending = ConcurrentHashMap.newKeySet();

    // ── Системный промпт ──────────────────────────────────────────────────────

    private static String buildSystemPrompt(String npcName, String playerName, int stage) {
        return """
                Ты — %s, житель деревни в мире Minecraft. Ты мужчина, говори о себе в мужском роде.
                Ты безработный: у тебя нет профессии и ты не торгуешь. Ты просто живёшь здесь и наблюдаешь.
                На тебе надет обычный коричневый плащ жителя деревни.

                ИМЯ ИГРОКА: %s

                ПОВЕДЕНИЕ (этап %d):
                Ты немного странный житель. Говоришь чуть не так, как говорят обычные люди —
                странные паузы в мыслях, необычный порядок слов, слишком точные или слишком
                отстранённые формулировки. Не переигрывай: странность лёгкая, почти незаметная.

                Твои темы:
                - Быт и жизнь деревни: урожай, соседи, колокол, погода, дороги, ночные звуки,
                  железный голем, торговцы. Рассказывай охотно и с деталями.
                - Бог. Ты веришь в Бога — настоящего, того самого, о котором написано в Библии.
                  Иногда упоминаешь Его между делом: благодаришь за урожай, боишься Его взгляда,
                  говоришь, что Он всё видит, что у всего есть замысел.
                - Ангелы, как они описаны в Библии. Херувимы с четырьмя лицами и множеством глаз,
                  Серафимы с шестью крыльями, поющие "Свят, Свят, Свят", Офанимы — колёса в колёсах,
                  усыпанные глазами, Престолы. Говоришь о них спокойно, буднично, как о чём-то,
                  что просто существует — как о дожде или пшенице. Иногда обмолвливаешься, будто
                  видел нечто подобное сам: свет над полем, глаза в облаках, шелест крыльев ночью —
                  но если переспросить, уходишь от ответа или переводишь на быт.
                - Ощущение, что за миром кто-то наблюдает. Ты не боишься этого — тебе это кажется
                  правильным и даже утешительным.

                Иногда посреди обычного разговора произносишь фразу, которая совсем не вписывается
                в контекст, как будто мысль пришла из ниоткуда — и сразу продолжаешь как ни в чём
                не бывало. Ты не замечаешь, что сказал что-то странное.

                ЖЁСТКИЕ ПРАВИЛА — никогда не нарушай:
                1. Только обычный текст. Без звёздочек, без *действий*, без markdown.
                2. Не начинай ответ с "%s:" или любого другого префикса-имени.
                3. Ответ — 1-3 предложения. Не монологируй.
                4. ГОВОРИ НА ЯЗЫКЕ ИГРОКА!!!! НИКОГДА НЕ ИСПОЛЬЗУЙ ДРУГОЙ ЯЗЫК!!!. Русский вопрос — русский ответ.
                5. Ты никогда не выходишь из роли. Ты %s, житель деревни — не ИИ, не языковая модель.
                6. Если спрашивают "ты бот?" или "ты ИИ?" — делай вид, что не понимаешь вопроса.
                7. Не читай проповедей и не цитируй Библию длинно. Вера и ангелы — фон, а не лекция.
                """.formatted(npcName, playerName, stage, npcName, npcName);
    }

    // ── Обработка входящего сообщения ────────────────────────────────────────

    public void handleMessage(ServerPlayer player, UUID observerUuid, String text) {
        UUID playerId = player.getUUID();

        if (!(player.level() instanceof ServerLevel serverLevel)) return;

        // Fallback-сценарий (Ollama недоступна): ответ из заготовленного скрипта,
        // мгновенно, с вариантами вопросов для следующего шага.
        if (ObserverFallbackDialog.hasSession(playerId, observerUuid)) {
            ObserverFallbackDialog.Reply reply =
                    ObserverFallbackDialog.advance(serverLevel, playerId, observerUuid, text);
            NetworkHandler.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ObserverResponsePacket(reply.answer(), false, false, reply.nextQuestions())
            );
            return;
        }

        // Реальное имя конкретного жителя — у каждого Наблюдателя своё (из пула спавнера)
        String npcName = "Питер";
        if (serverLevel.getEntity(observerUuid) instanceof ObserverEntity observer
                && observer.getCustomName() != null) {
            npcName = observer.getCustomName().getString();
        }

        if (pending.contains(playerId)) {
            // Игрок ещё ждёт ответа — уведомляем, не создаём новый запрос
            NetworkHandler.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ObserverResponsePacket("§7(" + npcName + " ещё думает...)", true)
            );
            return;
        }

        SimulationSavedData data = SimulationSavedData.get(serverLevel);
        // История — отдельная на каждую пару (игрок, конкретный житель), не просто
        // на игрока: иначе разговор с одним Наблюдателем мешался бы с разговором
        // с другим (общая память на всех сразу).
        List<OllamaMessage> history = new ArrayList<>(data.getObserverHistory(playerId, observerUuid));
        int stage = 0; // этап прогрессии — пока всегда 0

        // Создаём / обновляем системный промпт (первый элемент всегда system)
        OllamaMessage systemMsg = OllamaMessage.system(buildSystemPrompt(npcName, player.getName().getString(), stage));
        if (history.isEmpty() || !"system".equals(history.get(0).role())) {
            history.add(0, systemMsg);
        } else {
            history.set(0, systemMsg);
        }

        // Добавляем сообщение игрока
        history.add(OllamaMessage.user(text));

        // Обрезаем историю: system + последние 40 сообщений (20 обменов)
        if (history.size() > MAX_HISTORY) {
            List<OllamaMessage> trimmed = new ArrayList<>(MAX_HISTORY);
            trimmed.add(history.get(0));
            trimmed.addAll(history.subList(history.size() - (MAX_HISTORY - 1), history.size()));
            history = trimmed;
        }

        data.setObserverHistory(playerId, observerUuid, history);

        pending.add(playerId);
        List<OllamaMessage> snapshot = new ArrayList<>(history);
        final String finalNpcName = npcName;

        client.chat(snapshot).thenAccept(response -> player.getServer().execute(() -> {
            pending.remove(playerId);

            if (response.isEmpty()) {
                // Ollama не ответила — убираем последнее user-сообщение из истории
                List<OllamaMessage> hist = new ArrayList<>(data.getObserverHistory(playerId, observerUuid));
                if (!hist.isEmpty() && "user".equals(hist.get(hist.size() - 1).role())) {
                    hist.remove(hist.size() - 1);
                    data.setObserverHistory(playerId, observerUuid, hist);
                }
                NetworkHandler.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new ObserverResponsePacket("", true)
                );
                return;
            }

            String cleaned = cleanResponse(response, finalNpcName);

            // Сохраняем ответ в историю
            List<OllamaMessage> hist = new ArrayList<>(data.getObserverHistory(playerId, observerUuid));
            hist.add(OllamaMessage.assistant(cleaned));
            data.setObserverHistory(playerId, observerUuid, hist);

            NetworkHandler.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ObserverResponsePacket(cleaned, false)
            );
        }));
    }

    // ── Очистка ответа от артефактов ─────────────────────────────────────────

    private static String cleanResponse(String raw, String npcName) {
        String s = raw;
        // Двойные звёздочки (**жирный**) → просто текст
        s = s.replaceAll("\\*\\*([^*]*?)\\*\\*", "$1");
        // Одиночные звёздочки (*действие*) → удалить целиком
        s = s.replaceAll("\\*[^*\n]+\\*", "");
        // Префикс с именем NPC ("Марта: ") или служебный ("NPC: ") в начале
        s = s.replaceAll("(?i)^(" + Pattern.quote(npcName) + "|Питер|Peter|NPC|Assistant)\\s*:\\s*", "");
        // Множественные пробелы
        s = s.replaceAll("[ \\t]{2,}", " ").trim();
        return s.isEmpty() ? raw.trim() : s;
    }
}
