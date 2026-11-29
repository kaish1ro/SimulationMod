package com.eternity.simulation.command;

import com.eternity.simulation.SimulationSavedData;
import com.eternity.simulation.balance.MobStage;
import com.eternity.simulation.balance.WorldTier;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Debug commands for world and mob difficulty scaling. */
public final class BalanceCommand {

    private BalanceCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("simbalance")
            .requires(src -> src.hasPermission(2))
            .then(Commands.literal("difficulty")
                .then(Commands.literal("status")
                    .executes(ctx -> {
                        CommandSourceStack src = ctx.getSource();
                        MinecraftServer server = src.getServer();
                        ServerLevel overworld = server.overworld();
                        SimulationSavedData data = SimulationSavedData.get(overworld);

                        int tier = WorldTier.compute(server);
                        WorldTier.TierStats stats = WorldTier.stats(tier);

                        src.sendSystemMessage(Component.literal("§e[simbalance] §fМировой тир: §6" + tier + "/5"));
                        src.sendSystemMessage(Component.literal(
                            "§7  wither убит: §f" + data.isWitherDefeated()
                                + "§7  |  дракон убит: §f" + data.isDragonDefeated()
                                + "§7  |  доп. мир пройден: §f" + data.isExtraDimensionExplored()));
                        src.sendSystemMessage(Component.literal(String.format(
                            "§7  Множитель капа брони Legendary Monsters: §fx%.2f",
                            stats.armorMult())));

                        if (!data.isDragonDefeated()) {
                            src.sendSystemMessage(Component.literal(
                                "§7  Скейл мобов: §fнеактивен §7(дракон ещё не убит)."));
                            return 1;
                        }

                        int mobStage = MobStage.compute(server);
                        double stageMult = MobStage.multiplier(mobStage);
                        src.sendSystemMessage(Component.literal(String.format(
                            "§7  Этап прогрессии: §6%d §7(множитель этапа §fx%.2f§7, максимум подключённого — %d/6)",
                            mobStage, stageMult, MobStage.MAX_WIRED_STAGE)));

                        double override = data.getMobScaleDaysOverride();
                        double daysElapsed;
                        if (override >= 0) {
                            daysElapsed = override;
                            src.sendSystemMessage(Component.literal(
                                "§7  §c[override активен]§7 — дни заданы вручную, не из реального времени."));
                        } else {
                            long defeatedAt = data.getDragonDefeatedAt();
                            if (defeatedAt <= 0) {
                                src.sendSystemMessage(Component.literal(
                                    "§7  Посуточный бонус: §fждёт первого тика §7(таймер ещё не зафиксирован)."));
                                return 1;
                            }
                            daysElapsed = (overworld.getGameTime() - defeatedAt) / 24000.0;
                        }

                        // Те же формулы, что в ModEvents.onMobSpawnForScaling:
                        // HP — плоский +1 за каждые 10 дней (потолок +20), атака — +10%/10 дней (потолок +100%)
                        double hpDailyBonus    = Math.min(20.0, Math.floor(daysElapsed / 10.0));
                        double attackDailyFrac = Math.min(1.0, daysElapsed * 0.01);
                        src.sendSystemMessage(Component.literal(String.format(
                            "§7  Посуточный бонус (%.1f дн. с убийства дракона): §f+%.0f HP плоско§7 (потолок +20), §f+%.0f%% атаки §7(потолок +100%%).",
                            daysElapsed, hpDailyBonus, attackDailyFrac * 100)));
                        src.sendSystemMessage(Component.literal(String.format(
                            "§7  Итог для базового HP=100: §ffinalHP = 100×%.2f + %.0f = §6%.0f",
                            stageMult, hpDailyBonus, 100 * stageMult + hpDailyBonus)));
                        src.sendSystemMessage(Component.literal(
                            "§7  Только в Overworld/Nether/End, не на боссов. Не действует на: threateningly_mobs, "
                                + "divinerpg, block_factorys_bosses, тег mob_scaling_exempt. "
                                + "§7Применяется §fодин раз при спавне§7 — на уже заспавненных мобов задним числом не подействует."));
                        return 1;
                    })
                )
                .then(Commands.literal("setdays")
                    .requires(src -> src.hasPermission(2))
                    .then(Commands.argument("days", IntegerArgumentType.integer(0, 3650))
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            ServerLevel overworld = src.getServer().overworld();
                            int days = IntegerArgumentType.getInteger(ctx, "days");

                            // Override не завязан на gameTime/dragonDefeatedAt вообще — просто говорим
                            // "прошло N дней" напрямую, без риска уйти в 0/отрицательные тики.
                            SimulationSavedData data = SimulationSavedData.get(overworld);
                            data.setDragonDefeated(true);
                            data.setMobScaleDaysOverride(days);

                            ctx.getSource().sendSuccess(() -> Component.literal(
                                "§a[simbalance] §7Скейл мобов зафиксирован как будто прошло §f" + days
                                    + " §7дн. с убийства дракона (override, время мира не трогали). "
                                    + "§7Действует на §fновых§7 мобов — старых нужно переспавнить."), true);
                            return 1;
                        })
                    )
                )
                .then(Commands.literal("cleardays")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> {
                        ServerLevel overworld = ctx.getSource().getServer().overworld();
                        SimulationSavedData.get(overworld).clearMobScaleDaysOverride();
                        ctx.getSource().sendSuccess(() -> Component.literal(
                            "§a[simbalance] §7Override снят — скейл мобов снова считается по реальному времени."), true);
                        return 1;
                    })
                )
            ));
    }
}
