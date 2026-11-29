package com.eternity.simulation.village;

import com.eternity.simulation.SimulationSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import java.util.UUID;

public class PlotGuideEntity extends Villager {
    public UUID targetPlayer;
    private boolean greeted;
    private int encounterTicks;

    public PlotGuideEntity(EntityType<? extends Villager> type, Level level) {
        super(type, level);
        setCustomName(Component.literal("Житель лесной деревни"));
        setCustomNameVisible(true);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        // The villager brain would otherwise walk home or acquire an unrelated workstation.
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        PlotVillageData data = PlotVillageData.get(level);
        if (SimulationSavedData.get(level).isDragonDefeated()) {
            data.guide = null;
            data.setDirty();
            discard();
            return;
        }
        if (targetPlayer == null) return;
        encounterTicks++;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(targetPlayer);
        if (player != null && player.level() == level && tickCount % 20 == 0) {
            getLookControl().setLookAt(player);
            if (distanceToSqr(player) > 9) getNavigation().moveTo(player, 0.65);
            else {
                getNavigation().stop();
                if (!greeted) {
                    player.sendSystemMessage(Component.literal("Житель: Подожди! Моей деревне нужна помощь. Поговори со мной."));
                    greeted = true;
                }
            }
        }
        if (data.discovered) {
            targetPlayer = null;
            getNavigation().stop();
            var home = PlotVillageManager.home(level, data);
            moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
        } else if (encounterTicks > 2400) {
            data.guide = null;
            data.nextEncounter = level.getGameTime() + 6000;
            data.setDirty();
            discard();
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            if (!PlotVillageData.get(serverPlayer.server.overworld()).mappedPlayers.contains(player.getUUID())) {
                PlotVillageManager.giveMap(serverPlayer);
            }
            serverPlayer.sendSystemMessage(Component.literal(
                    "Житель: На деревню нападают. Я отметил её на карте. Приходи, когда будешь готов помочь."));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (targetPlayer != null) tag.putUUID("PlotTarget", targetPlayer);
        tag.putBoolean("PlotGreeted", greeted);
        tag.putInt("PlotTicks", encounterTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        targetPlayer = tag.hasUUID("PlotTarget") ? tag.getUUID("PlotTarget") : null;
        greeted = tag.getBoolean("PlotGreeted");
        encounterTicks = tag.getInt("PlotTicks");
    }
}
