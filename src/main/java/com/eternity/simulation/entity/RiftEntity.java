package com.eternity.simulation.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Разлом — огромная вертикальная трещина в небе.
 *
 * <p>Четыре типа ({@link RiftType}), каждый со своим пулом мобов и текстурой.
 * Элитный разлом ({@code ELITE}) вдвое больше обычного.
 *
 * <p>Конечный автомат: IDLE → ACTIVE → CLOSING → despawn
 */
public class RiftEntity extends Entity {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final String MOD_ID = "threateningly_mobs";

    // ── Synched Data ──────────────────────────────────────────────────────────

    private static final EntityDataAccessor<Byte>  DATA_STATE    =
        SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_FIXED_YAW =
        SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CLOSING_PROGRESS =
        SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte>  DATA_TYPE     =
        SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BYTE);

    // ── Тип разлома ───────────────────────────────────────────────────────────

    /**
     * Тип разлома определяет текстуру, пул мобов и размер.
     *
     * <p>HP-суммы пулов (сумма базового здоровья всех 6 видов):
     * <ul>
     *   <li>RED    — 197 HP</li>
     *   <li>PURPLE — 294 HP</li>
     *   <li>BLUE   — 190 HP</li>
     *   <li>ELITE  — 100 HP (один вид, 2× размер разлома)</li>
     * </ul>
     */
    public enum RiftType {
        /**
         * Красная (огненная). Мобы: Flamelarva, Fire Lizard, Sandworm,
         * Forest Drake, Tall Mouse, Elite Zombie Warrior. HP пула: 197.
         * 50 мобов → ~1642 суммарного HP.
         */
        RED((byte) 0, "rift1", new String[]{
            "flamelarva", "fire_lizard", "sandworm",
            "forest_drake", "tall_mouse", "elite_zombie_warrior"
        }, 1f, 50),

        /**
         * Фиолетовая (тёмная). Мобы: Nibbler, Devourer, Snow Servent,
         * Castylosaurus, Cannon Crab, Ore Drill. HP пула: 294.
         * 33 моба → ~1617 суммарного HP.
         */
        PURPLE((byte) 1, "rift2", new String[]{
            "nibbler", "devourer", "snow_servent",
            "dracoscorpius", "cannon_crab", "ore_drill"
        }, 1f, 33),

        /**
         * Голубая (ледяная). Мобы: Mega Aphid, Ice Weaver, Beast Horseshoe Crab,
         * Tide Specter, Cave Hunter, Hydra Cub. HP пула: 190.
         * 52 моба → ~1647 суммарного HP.
         */
        BLUE((byte) 2, "rift3", new String[]{
            "mega_aphid", "ice_weaver", "beast_horsehoe_crab",
            "tide_specter", "cave_hunter", "hydra_cub"
        }, 1f, 52),

        /**
         * Элитная. Моб: Skeleton Predator (100 HP).
         * 16 мобов → ~1600 суммарного HP. Разлом вдвое больше остальных.
         */
        ELITE((byte) 3, "rift4", new String[]{
            "skeleton_predator"
        }, 2f, 16);

        public  final byte     id;
        /** Имя файла текстуры без расширения (под assets/simulation/textures/entity/). */
        public  final String   textureName;
        /** Возможные мобы для случайного выбора при спавне волны. */
        public  final String[] mobPool;
        /** Множитель размера (1.0 = стандартный 50×5, 2.0 = 100×10). */
        public  final float    sizeScale;
        /** Суммарное количество мобов за весь разлом (~1600 суммарного HP). */
        public  final int      totalMobs;

        RiftType(byte id, String textureName, String[] mobPool, float sizeScale, int totalMobs) {
            this.id          = id;
            this.textureName = textureName;
            this.mobPool     = mobPool;
            this.sizeScale   = sizeScale;
            this.totalMobs   = totalMobs;
        }

        public static RiftType fromId(byte id) {
            for (RiftType t : values()) if (t.id == id) return t;
            return RED;
        }
    }

    // ── Состояния ─────────────────────────────────────────────────────────────

    public enum State {
        IDLE   ((byte) 0),
        ACTIVE ((byte) 1),
        CLOSING((byte) 2);

        public final byte id;
        State(byte id) { this.id = id; }

        public static State fromId(byte id) {
            for (State s : values()) if (s.id == id) return s;
            return IDLE;
        }
    }

    // ── Базовые размеры (до применения sizeScale) ─────────────────────────────

    public static final float BASE_LENGTH = 50f;
    public static final float BASE_HEIGHT = 5f;

    // ── Константы ─────────────────────────────────────────────────────────────

    public static final int ACTIVATION_RANGE  = 150;
    public static final int CLOSING_DURATION  = 200;

    private static final int SPAWN_COOLDOWN_MIN = 400;   // 20 секунд
    private static final int SPAWN_COOLDOWN_MAX = 480;   // 24 секунды
    // Элитный разлом спавнит волны заметно реже (по просьбе — «слишком часто»).
    private static final int ELITE_SPAWN_COOLDOWN_MIN = 800;   // 40 секунд
    private static final int ELITE_SPAWN_COOLDOWN_MAX = 960;   // 48 секунд
    private static final int BATCH_MIN          = 3;
    private static final int BATCH_MAX          = 6;
    private static final double ELITE_MOB_HP_CAP = 120.0;

    /** Волны 1..FOLLOW_WAVES маршируют к дому игрока; дальнейшие — тетеринг у разлома. */
    private static final int FOLLOW_WAVES = 3;
    /** Через столько тиков после активации разлома начинаются overflow-волны (1 игровой день). */
    private static final long OVERFLOW_DELAY_TICKS = 24_000L;
    /** Волны 4+ спавнятся только когда игрок в этом радиусе от разлома. */
    private static final double PROXIMITY_SPAWN_RANGE = 64.0;
    /** Тетеринг мобов волн 4+ вокруг разлома. */
    private static final double TETHER_RADIUS = 24.0;
    private static final double TETHER_HEIGHT = 16.0;
    /** Бюджетный моб, ушедший дальше этого от разлома, больше не мешает закрытию (стал «прорвавшимся»). */
    private static final double LEAVE_RADIUS = 40.0;
    private static final double FOLLOW_SPEED = 1.1;
    private static final double TETHER_SPEED = 1.0;

    /** Чанк-тикет, удерживающий загрузку под марширующими мобами и под самим активным разломом. */
    public static final TicketType<ChunkPos> RIFT_FOLLOW_TICKET =
            TicketType.create("simulation_rift_follow",
                    java.util.Comparator.comparingLong(ChunkPos::toLong), 200);

    private enum WaveKind { FOLLOW_BUDGET, TETHER_BUDGET, OVERFLOW }

    // ── Серверное состояние ───────────────────────────────────────────────────

    /** Живые бюджетные мобы у разлома — блокируют закрытие. */
    private final Set<UUID> activeMobs   = new HashSet<>();
    /** Overflow-мобы (наказание) — закрытию не мешают, при закрытии удаляются. */
    private final Set<UUID> overflowMobs = new HashSet<>();
    /** Марширующие мобы, под которыми держим чанки, пока они в пути. */
    private final Set<UUID> followMobs   = new HashSet<>();
    private int  totalSpawned    = 0;
    private int  waveCount       = 0;
    private long activatedAt     = 0L;
    private int  spawnCooldown   = SPAWN_COOLDOWN_MIN;
    private int  overflowCooldown = 0;
    private int  closingTicks    = 0;

    // ── Конструктор ───────────────────────────────────────────────────────────

    public RiftEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    // ── Synched Data ──────────────────────────────────────────────────────────

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_STATE,            State.IDLE.id);
        entityData.define(DATA_FIXED_YAW,        0f);
        entityData.define(DATA_CLOSING_PROGRESS, 0f);
        entityData.define(DATA_TYPE,             RiftType.RED.id);
    }

    public State    getState()            { return State.fromId(entityData.get(DATA_STATE)); }
    private void    setState(State s)     { entityData.set(DATA_STATE, s.id); }

    public float    getFixedYaw()         { return entityData.get(DATA_FIXED_YAW); }
    public void     setFixedYaw(float y)  { entityData.set(DATA_FIXED_YAW, y); }

    public float    getClosingProgress()  { return entityData.get(DATA_CLOSING_PROGRESS); }

    public RiftType getRiftType()               { return RiftType.fromId(entityData.get(DATA_TYPE)); }
    public void     setRiftType(RiftType t)     { entityData.set(DATA_TYPE, t.id); }

    /** Длина разлома с учётом типа (50 или 100 блоков). */
    public float getLength()   { return BASE_LENGTH * getRiftType().sizeScale; }
    /** Высота разлома с учётом типа. */
    public float getHeight()   { return BASE_HEIGHT * getRiftType().sizeScale; }

    /** Принудительно переводит разлом в состояние закрытия (без счётчиков прогрессии). */
    public void forceClose() {
        entityData.set(DATA_STATE, State.CLOSING.id);
    }

    // ── Тик ──────────────────────────────────────────────────────────────────

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) tickClient();
        else                        tickServer();
    }

    private void tickServer() {
        if (!(level() instanceof ServerLevel sl)) return;

        switch (getState()) {

            case IDLE -> {
                Player nearest = sl.getNearestPlayer(this, ACTIVATION_RANGE);
                if (nearest != null) {
                    setState(State.ACTIVE);
                    spawnCooldown = 40;
                    playSpawnSounds(sl);
                    LOGGER.info("[RiftEntity][{}] Activated near '{}'",
                            getRiftType(), nearest.getName().getString());
                }
            }

            case ACTIVE -> {
                // Держим сам разлом прогруженным, пока он активен — тогда он тикает даже
                // если игрок ушёл (волны 1-3 и overflow продолжают идти к базе), и
                // RiftManager по getEntity не считает его пропавшим и не плодит второй.
                keepRiftLoaded(sl);

                if (activatedAt <= 0) activatedAt = sl.getGameTime();

                maintainMobs(sl);

                int totalMobs = getRiftType().totalMobs;

                // ── Бюджетные волны ──────────────────────────────────────────────
                if (totalSpawned < totalMobs && --spawnCooldown <= 0) {
                    if (waveCount < FOLLOW_WAVES) {
                        // Волны 1-3: маршируют к дому игрока, спавнятся независимо от него.
                        spawnWave(sl, WaveKind.FOLLOW_BUDGET);
                        waveCount++;
                        spawnCooldown = nextCooldown(sl.random);
                    } else if (nearestActivePlayerWithin(sl, PROXIMITY_SPAWN_RANGE) != null) {
                        // Волны 4+: только когда игрок реально рядом с разломом,
                        // чтобы он не наткнулся на заранее наспавненную ораву.
                        spawnWave(sl, WaveKind.TETHER_BUDGET);
                        waveCount++;
                        spawnCooldown = nextCooldown(sl.random);
                    } else {
                        spawnCooldown = 20; // игрока рядом нет — ждём, перепроверяем раз в секунду
                    }
                }

                // ── Overflow-волны (наказание за незакрытый за сутки разлом) ──────
                if (sl.getGameTime() - activatedAt >= OVERFLOW_DELAY_TICKS) {
                    if (--overflowCooldown <= 0) {
                        spawnWave(sl, WaveKind.OVERFLOW);
                        overflowCooldown = nextCooldown(sl.random);
                    }
                }

                // Фоновые звуки пока разлом открыт (напрямую игрокам — без затухания)
                if (this.tickCount % 100 == 0) {
                    playDirect(sl, net.minecraft.sounds.SoundEvents.BEACON_AMBIENT,
                            net.minecraft.sounds.SoundSource.AMBIENT, 0.5f, 0.7f);
                }
                if (this.tickCount % 400 == 0 && this.tickCount > 0) {
                    playDirect(sl, net.minecraft.sounds.SoundEvents.WARDEN_AMBIENT,
                            net.minecraft.sounds.SoundSource.AMBIENT, 0.3f, 0.8f);
                }

                // Закрытие: бюджет исчерпан И у разлома не осталось живых бюджетных мобов.
                // Overflow-мобы и ушедшие к базе маршевые мобы закрытию не мешают.
                if (totalSpawned >= totalMobs && activeMobs.isEmpty()) {
                    discardOverflowMobs(sl);
                    setState(State.CLOSING);
                    playClosingSounds(sl);
                    LOGGER.info("[RiftEntity][{}] Budget cleared, closing", getRiftType());
                }
            }

            case CLOSING -> {
                if (closingTicks == 0) discardOverflowMobs(sl);
                float progress = Math.min(1f, ++closingTicks / (float) CLOSING_DURATION);
                entityData.set(DATA_CLOSING_PROGRESS, progress);
                if (progress >= 1f) {
                    RiftManager.INSTANCE.onRiftClosed(this.getUUID(), this.getRiftType());
                    this.discard();
                }
            }
        }
    }

    // ── Звуки ─────────────────────────────────────────────────────────────────

    /** Радиус (блоки) в котором игроки слышат звуки разлома напрямую. */
    private static final double SOUND_RANGE_SQ = 300.0 * 300.0;

    /**
     * Отправляет звук напрямую каждому игроку в радиусе {@code SOUND_RANGE_SQ}.
     * Не зависит от позиции разлома — нет дистанционного затухания.
     */
    private void playDirect(ServerLevel sl,
                             net.minecraft.sounds.SoundEvent sound,
                             net.minecraft.sounds.SoundSource source,
                             float volume, float pitch) {
        for (net.minecraft.server.level.ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(this) <= SOUND_RANGE_SQ) {
                p.playNotifySound(sound, source, volume, pitch);
            }
        }
    }

    private void playSpawnSounds(ServerLevel sl) {
        // Слой 1 — низкий гул (напрямую → не режется расстоянием)
        playDirect(sl, net.minecraft.sounds.SoundEvents.WARDEN_SONIC_BOOM,
                net.minecraft.sounds.SoundSource.AMBIENT, 0.4f, 0.3f);
        // Слой 2 — разрыв ткани реальности
        playDirect(sl, net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER,
                net.minecraft.sounds.SoundSource.AMBIENT, 0.3f, 1.8f);
        // Слой 3 — финальный "хлопок"
        playDirect(sl, net.minecraft.sounds.SoundEvents.END_PORTAL_SPAWN,
                net.minecraft.sounds.SoundSource.AMBIENT, 0.8f, 1.0f);
    }

    private void playClosingSounds(ServerLevel sl) {
        // Схлопывание
        playDirect(sl, net.minecraft.sounds.SoundEvents.WARDEN_DEATH,
                net.minecraft.sounds.SoundSource.AMBIENT, 0.6f, 0.8f);
        // Финальный щелчок
        playDirect(sl, net.minecraft.sounds.SoundEvents.PORTAL_TRIGGER,
                net.minecraft.sounds.SoundSource.AMBIENT, 0.3f, 0.5f);
    }

    // ── Поддержка мобов + чанков ──────────────────────────────────────────────

    /** Держит чанк под самим разломом прогруженным (и тикающим), пока он активен. */
    private void keepRiftLoaded(ServerLevel sl) {
        ChunkPos cp = new ChunkPos(blockPosition());
        sl.getChunkSource().addRegionTicket(RIFT_FOLLOW_TICKET, cp, 2, cp);
    }

    /**
     * Раз в тик: обслуживает наборы мобов — чистит бюджетные (мёртвые/ушедшие
     * дальше LEAVE_RADIUS больше не мешают закрытию), overflow (только мёртвых),
     * держит чанки под марширующими и капает HP элитных.
     */
    private void maintainMobs(ServerLevel sl) {
        boolean elite = getRiftType() == RiftType.ELITE;
        double leaveSq = LEAVE_RADIUS * LEAVE_RADIUS;

        activeMobs.removeIf(u -> {
            Entity e = sl.getEntity(u);
            if (e == null || !e.isAlive()) return true;
            double dx = e.getX() - getX(), dz = e.getZ() - getZ();
            if (dx * dx + dz * dz > leaveSq) return true;   // прорвался к базе — больше не считаем
            if (elite) capEliteHp(e);
            return false;
        });

        overflowMobs.removeIf(u -> {
            Entity e = sl.getEntity(u);
            if (e == null || !e.isAlive()) return true;
            if (elite) capEliteHp(e);
            return false;
        });

        followMobs.removeIf(u -> {
            Entity e = sl.getEntity(u);
            if (e == null || !e.isAlive()) return true;                              // умер/дошёл и выгрузился
            if (!e.getPersistentData().getBoolean("rift_traveling")) return true;    // дошёл до базы
            ChunkPos cp = new ChunkPos(e.blockPosition());
            sl.getChunkSource().addRegionTicket(RIFT_FOLLOW_TICKET, cp, 2, cp);
            return false;
        });
    }

    private void capEliteHp(Entity e) {
        if (!(e instanceof Mob mob)) return;
        var maxHpAttr = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (maxHpAttr != null && maxHpAttr.getBaseValue() > ELITE_MOB_HP_CAP) {
            maxHpAttr.setBaseValue(ELITE_MOB_HP_CAP);
            if (mob.getHealth() > ELITE_MOB_HP_CAP) mob.setHealth((float) ELITE_MOB_HP_CAP);
        }
    }

    private void discardOverflowMobs(ServerLevel sl) {
        for (UUID u : overflowMobs) {
            Entity e = sl.getEntity(u);
            if (e != null && e.isAlive()) e.discard();
        }
        overflowMobs.clear();
    }

    private int nextCooldown(RandomSource r) {
        if (getRiftType() == RiftType.ELITE) {
            return ELITE_SPAWN_COOLDOWN_MIN + r.nextInt(ELITE_SPAWN_COOLDOWN_MAX - ELITE_SPAWN_COOLDOWN_MIN);
        }
        return SPAWN_COOLDOWN_MIN + r.nextInt(SPAWN_COOLDOWN_MAX - SPAWN_COOLDOWN_MIN);
    }

    @Nullable
    private ServerPlayer nearestActivePlayerWithin(ServerLevel sl, double range) {
        ServerPlayer best = null;
        double bestSq = range * range;
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double d = p.distanceToSqr(this);
            if (d <= bestSq) { bestSq = d; best = p; }
        }
        return best;
    }

    // ── Спавн волны ───────────────────────────────────────────────────────────

    private void spawnWave(ServerLevel level, WaveKind kind) {
        int base    = BATCH_MIN + level.random.nextInt(BATCH_MAX - BATCH_MIN + 1);
        int players = Math.max(1, level.players().size());
        // Умножаем на 1.5 за каждого игрока: 1→base, 2→base×1.5, 3→base×2.25 …
        int count   = (int)(base * Math.pow(1.5, players - 1));
        if (kind != WaveKind.OVERFLOW) {
            count = Math.min(count, getRiftType().totalMobs - totalSpawned);
        }
        if (count <= 0) return;

        double yawRad = Math.toRadians(getFixedYaw());
        double dirX   = Math.cos(yawRad);
        double dirZ   = Math.sin(yawRad);
        float  halfLen = getLength() / 2f;

        boolean follow = (kind == WaveKind.FOLLOW_BUDGET || kind == WaveKind.OVERFLOW);
        boolean elite  = getRiftType() == RiftType.ELITE;

        // Цель следования: точка возрождения (дом) ближайшего игрока; если у него
        // дефолтный worldspawn / спавн в другом измерении — fixedTarget == null,
        // и RiftFollowGoal ведёт моба к ближайшему игроку вживую.
        BlockPos fixedTarget = null;
        if (follow) {
            ServerPlayer p = nearestActivePlayerWithin(level, Double.MAX_VALUE);
            if (p != null) {
                BlockPos respawn = p.getRespawnPosition();
                if (respawn != null && p.getRespawnDimension() == level.dimension()) {
                    fixedTarget = respawn;
                }
            }
        }

        String[] pool = getRiftType().mobPool;

        for (int i = 0; i < count; i++) {
            double t = (level.random.nextDouble() - 0.5) * halfLen * 2;
            double x = getX() + t * dirX + (level.random.nextDouble() - 0.5) * 3;
            double y = getY() - 1.5;
            double z = getZ() + t * dirZ + (level.random.nextDouble() - 0.5) * 3;

            String mobId = pool[level.random.nextInt(pool.length)];
            Mob mob = createModMob(level, mobId);
            if (mob == null) continue;

            mob.moveTo(x, y, z, level.random.nextFloat() * 360f, 0f);
            mob.addTag("rift_mob");
            mob.addTag("rift_type_" + getRiftType().name().toLowerCase());
            mob.finalizeSpawn(level,
                    level.getCurrentDifficultyAt(mob.blockPosition()),
                    MobSpawnType.MOB_SUMMONED, null, null);
            // Запрещаем деспавн — моб обязан быть убит игроком, не исчезнуть сам
            mob.setPersistenceRequired();

            // Мобы разлома (threateningly_mobs) — наземные, без AI плавания. По
            // умолчанию навигация либо избегает воду (застревают на берегу, путь
            // "не находится"), либо всё равно лезет в неё и тонет на полпути.
            // Снимаем штраф на WATER/WATER_BORDER (ходьба по воде = как по суше)
            // и включаем плавучесть — от утопления защищены отдельно, см.
            // ModEvents.onLivingHurt/onRiftMobAirSupply.
            mob.getNavigation().setCanFloat(true);
            mob.setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.WATER, 0.0F);
            mob.setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.WATER_BORDER, 0.0F);

            // Элитный разлом чуть ослаблен по прямому запросу — HP мобов капается на 120
            // (skeleton_predator и так 100 базово, это защитный потолок на будущее/finalizeSpawn-бонусы).
            if (elite) {
                var maxHpAttr = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (maxHpAttr != null && maxHpAttr.getBaseValue() > ELITE_MOB_HP_CAP) {
                    maxHpAttr.setBaseValue(ELITE_MOB_HP_CAP);
                    mob.setHealth((float) ELITE_MOB_HP_CAP);
                }
            }

            // ИИ-цель
            if (follow) {
                // Флаг ставим сразу — иначе maintainMobs на первом же тике примет
                // моба за «дошедшего» (цель ещё не запустилась) и снимет чанк-загрузку.
                mob.getPersistentData().putBoolean("rift_traveling", true);
                mob.goalSelector.addGoal(1, new RiftFollowGoal(mob, fixedTarget, FOLLOW_SPEED));
            } else {
                mob.goalSelector.addGoal(1, new RiftTetherGoal(
                        mob, blockPosition(), TETHER_RADIUS, TETHER_HEIGHT, TETHER_SPEED));
            }
            if (kind == WaveKind.OVERFLOW) {
                mob.addTag("rift_no_drop");   // overflow не даёт пыли пространства
            }

            if (level.addFreshEntity(mob)) {
                UUID id = mob.getUUID();
                if (kind == WaveKind.OVERFLOW) {
                    overflowMobs.add(id);
                } else {
                    activeMobs.add(id);
                    totalSpawned++;
                }
                if (follow) followMobs.add(id);
            }
        }

        LOGGER.debug("[RiftEntity][{}] Wave {} ({}), budget {}/{}",
                getRiftType(), waveCount, kind, totalSpawned, getRiftType().totalMobs);
    }

    @Nullable
    private static Mob createModMob(ServerLevel level, String name) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(
                new ResourceLocation(MOD_ID, name));
        if (type == null) {
            LOGGER.warn("[RiftEntity] Unknown entity type: {}:{}", MOD_ID, name);
            return null;
        }
        Entity entity = type.create(level);
        return entity instanceof Mob m ? m : null;
    }

    // ── Клиентские частицы ───────────────────────────────────────────────────

    private void tickClient() {
        State state = getState();
        if (state == State.IDLE) return;

        RandomSource rng    = level().random;
        float closingProgress = getClosingProgress();
        float halfLen = (getLength() / 2f) * (1f - closingProgress);

        double yawRad = Math.toRadians(getFixedYaw());
        double dirX   = Math.cos(yawRad);
        double dirZ   = Math.sin(yawRad);

        int count = state == State.CLOSING ? 10 : 5;
        for (int i = 0; i < count; i++) {
            double t  = (rng.nextDouble() - 0.5) * 2 * halfLen;
            double px = getX() + t * dirX + (rng.nextDouble() - 0.5) * 1.5;
            double py = getY() + (rng.nextDouble() - 0.5) * getHeight();
            double pz = getZ() + t * dirZ + (rng.nextDouble() - 0.5) * 1.5;
            level().addParticle(ParticleTypes.PORTAL, px, py, pz,
                    (rng.nextDouble() - 0.5) * 0.3,
                    (rng.nextDouble() - 0.5) * 0.3,
                    (rng.nextDouble() - 0.5) * 0.3);
        }

        if (rng.nextFloat() < 0.4f) {
            double t        = (rng.nextDouble() - 0.5) * 2 * halfLen;
            double edgeSign = rng.nextBoolean() ? 1 : -1;
            level().addParticle(ParticleTypes.REVERSE_PORTAL,
                    getX() + t * dirX, getY() + edgeSign * getHeight() * 0.5, getZ() + t * dirZ,
                    (rng.nextDouble() - 0.5) * 0.2, edgeSign * 0.15, (rng.nextDouble() - 0.5) * 0.2);
        }

        if (state == State.CLOSING && rng.nextFloat() < 0.5f) {
            double side = rng.nextBoolean() ? halfLen : -halfLen;
            level().addParticle(ParticleTypes.LARGE_SMOKE,
                    getX() + side * dirX, getY() + (rng.nextDouble() - 0.5) * getHeight(), getZ() + side * dirZ,
                    -side * dirX * 0.05, 0, -side * dirZ * 0.05);
        }
    }

    // ── NBT ───────────────────────────────────────────────────────────────────

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(DATA_STATE,            tag.getByte("riftState"));
        entityData.set(DATA_FIXED_YAW,        tag.getFloat("fixedYaw"));
        entityData.set(DATA_CLOSING_PROGRESS, tag.getFloat("closingProgress"));
        entityData.set(DATA_TYPE,             tag.getByte("riftType"));
        totalSpawned    = tag.getInt("totalSpawned");
        spawnCooldown   = tag.getInt("spawnCooldown");
        closingTicks    = tag.getInt("closingTicks");
        waveCount       = tag.getInt("waveCount");
        activatedAt     = tag.getLong("activatedAt");
        overflowCooldown = tag.getInt("overflowCooldown");

        activeMobs.clear();
        ListTag list = tag.getList("activeMobs", 8);
        for (int i = 0; i < list.size(); i++) {
            try { activeMobs.add(UUID.fromString(list.getString(i))); }
            catch (IllegalArgumentException ignored) {}
        }

        overflowMobs.clear();
        ListTag over = tag.getList("overflowMobs", 8);
        for (int i = 0; i < over.size(); i++) {
            try { overflowMobs.add(UUID.fromString(over.getString(i))); }
            catch (IllegalArgumentException ignored) {}
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putByte("riftState",        entityData.get(DATA_STATE));
        tag.putFloat("fixedYaw",        entityData.get(DATA_FIXED_YAW));
        tag.putFloat("closingProgress", entityData.get(DATA_CLOSING_PROGRESS));
        tag.putByte("riftType",         entityData.get(DATA_TYPE));
        tag.putInt("totalSpawned",      totalSpawned);
        tag.putInt("spawnCooldown",     spawnCooldown);
        tag.putInt("closingTicks",      closingTicks);
        tag.putInt("waveCount",         waveCount);
        tag.putLong("activatedAt",      activatedAt);
        tag.putInt("overflowCooldown",  overflowCooldown);

        ListTag list = new ListTag();
        for (UUID uuid : activeMobs) list.add(StringTag.valueOf(uuid.toString()));
        tag.put("activeMobs", list);

        ListTag over = new ListTag();
        for (UUID uuid : overflowMobs) over.add(StringTag.valueOf(uuid.toString()));
        tag.put("overflowMobs", over);
    }

    // ── Разное ────────────────────────────────────────────────────────────────

    @Override public boolean isPickable()    { return false; }
    @Override public boolean shouldBeSaved() { return true; }
}
