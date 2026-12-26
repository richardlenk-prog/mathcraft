package dev.mathcraft.entity;

import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.village.WarService;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.EnumSet;

/**
 * Ein Wächter der Stadt: Ritter (Tor), Bogenschütze (Turm) oder Hauptmann. Er trägt Alltagskleidung aus seiner
 * Textur und darüber echte Rüstung, die Minecraft wie bei jedem Menschen-Modell zeichnet.
 */
public class GuardEntity extends PathfinderMob {
    /** Dorfart (siehe VillageRegistry), bestimmt die Kleidung. Wird an den Client übertragen. */
    private static final EntityDataAccessor<Integer> STYLE =
            SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);

    private boolean hasPost;
    private int postX;
    private int postY;
    private int postZ;
    /** Zuhause im Turm. */
    private boolean hasHome;
    private int homeX;
    private int homeY;
    private int homeZ;
    /** Nummer der eigenen Stadt (0 = unbekannt). */
    private int faction;
    /** Nummer der angegriffenen Stadt, 0 = kein Angreifer. */
    private int raidTarget;

    public GuardEntity(EntityType<? extends GuardEntity> type, Level level) {
        super(type, level);
    }

    static AttributeSupplier.Builder attributes(double health, double speed, double damage) {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    public int faction() {
        return faction;
    }

    public void setFaction(int villageId) {
        faction = villageId;
    }

    public int raidTarget() {
        return raidTarget;
    }

    public void joinRaid(int home, int target) {
        faction = home;
        raidTarget = target;
    }

    /** Feinde sind nur Angreifer und die Wächter genau der Stadt, die sie angreifen. */
    private boolean isEnemy(GuardEntity other) {
        if (raidTarget != 0) {
            return other.raidTarget == 0 && other.faction == raidTarget;
        }
        return other.raidTarget != 0 && other.raidTarget == faction;
    }

    private boolean isArcher() {
        return getType() == ModEntities.ARCHER;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // Der Typ steht hier schon fest, weil er im Konstruktor von Entity gesetzt wird.
        if (isArcher()) {
            goalSelector.addGoal(1, new ShootGoal());
        } else {
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, true));
        }
        goalSelector.addGoal(4, new ReturnToPostGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Nahkämpfer lassen Creeper in Ruhe, damit diese nicht an Häusern und Mauer explodieren.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
                (target, level) -> isArcher() || !(target instanceof Creeper)));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, GuardEntity.class, 10, false, false,
                (target, level) -> isEnemy((GuardEntity) target)));
    }

    /** Wächter greifen nie einander oder Dorfbewohner an, auch nicht nach einem verirrten Pfeil. */
    @Override
    public void setTarget(LivingEntity target) {
        if (target instanceof Villager || target instanceof GuardEntity guard && !isEnemy(guard)) {
            return;
        }
        super.setTarget(target);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STYLE, 0);
    }

    public int style() {
        return entityData.get(STYLE);
    }

    public void setStyle(int style) {
        entityData.set(STYLE, VillageRegistry.clampStyle(style));
    }

    public void setHome(int x, int y, int z) {
        hasHome = true;
        homeX = x;
        homeY = y;
        homeZ = z;
    }

    public int postX() {
        return postX;
    }

    public int postZ() {
        return postZ;
    }

    public void setPost(int x, int y, int z) {
        hasPost = true;
        postX = x;
        postY = y;
        postZ = z;
    }

    /**
     * Feste Ausrüstung: Ritter und Hauptmann in Eisen. Bogenschützen tragen keine Rüstung außer Lederhose und
     * Lederschuhen, dafür einen zufällig verzauberten Bogen. Nichts davon fällt beim Tod herunter.
     */
    public void equip() {
        if (isArcher()) {
            takeOff(EquipmentSlot.HEAD);
            takeOff(EquipmentSlot.CHEST);
            wear(EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS);
            wear(EquipmentSlot.FEET, Items.LEATHER_BOOTS);
            holdEnchantedBow();
            return;
        }
        wear(EquipmentSlot.HEAD, Items.IRON_HELMET);
        wear(EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
        wear(EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
        wear(EquipmentSlot.FEET, Items.IRON_BOOTS);
        wear(EquipmentSlot.MAINHAND, Items.IRON_SWORD);
        if (getType() == ModEntities.KNIGHT) {
            wear(EquipmentSlot.OFFHAND, Items.SHIELD);
        }
    }

    private void takeOff(EquipmentSlot slot) {
        if (!getItemBySlot(slot).isEmpty()) {
            setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    /** Jeder Schütze würfelt einmal: Stärke I-V, Schlag I-II oder Flamme. Der Bogen wird mit ihm gespeichert. */
    private void holdEnchantedBow() {
        ItemStack current = getMainHandItem();
        if (!current.is(Items.BOW) || !current.isEnchanted()) {
            ItemStack bow = new ItemStack(Items.BOW);
            var enchantments = level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            switch (getRandom().nextInt(3)) {
                case 0 -> bow.enchant(enchantments.getOrThrow(Enchantments.POWER), 1 + getRandom().nextInt(5));
                case 1 -> bow.enchant(enchantments.getOrThrow(Enchantments.PUNCH), 1 + getRandom().nextInt(2));
                default -> bow.enchant(enchantments.getOrThrow(Enchantments.FLAME), 1);
            }
            setItemSlot(EquipmentSlot.MAINHAND, bow);
        }
        setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    private void wear(EquipmentSlot slot, Item item) {
        if (!getItemBySlot(slot).is(item)) {
            setItemSlot(slot, new ItemStack(item));
        }
        setDropChance(slot, 0.0f);
    }

    /** Sorgt dafür, dass auch gerufene oder schon vorhandene Wächter immer vollständig gerüstet sind. */
    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount % 20 == 1) {
            equip();
            // Ist der Krieg vorbei, ziehen die Angreifer ab.
            if (raidTarget != 0 && !WarService.isActive(faction, raidTarget)) {
                discard();
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("post_set", hasPost ? 1 : 0);
        output.putInt("post_x", postX);
        output.putInt("post_y", postY);
        output.putInt("post_z", postZ);
        output.putInt("style", style());
        output.putInt("home_set", hasHome ? 1 : 0);
        output.putInt("home_x", homeX);
        output.putInt("home_y", homeY);
        output.putInt("home_z", homeZ);
        output.putInt("faction", faction);
        output.putInt("raid_target", raidTarget);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        hasPost = input.getInt("post_set").orElse(0) == 1;
        postX = input.getInt("post_x").orElse(0);
        postY = input.getInt("post_y").orElse(0);
        postZ = input.getInt("post_z").orElse(0);
        setStyle(input.getInt("style").orElse(0));
        hasHome = input.getInt("home_set").orElse(0) == 1;
        homeX = input.getInt("home_x").orElse(0);
        homeY = input.getInt("home_y").orElse(0);
        homeZ = input.getInt("home_z").orElse(0);
        faction = input.getInt("faction").orElse(0);
        raidTarget = input.getInt("raid_target").orElse(0);
    }

    /**
     * Tagesablauf ohne Feind: nachts auf den Posten, tagsüber daheim im Turm. Lange Wege werden in Etappen gelaufen.
     * Der Turmschütze wechselt zwischen Zimmer und Turmdach wie über eine Leiter.
     */
    private final class ReturnToPostGoal extends Goal {
        private int awaySince = -1;

        private ReturnToPostGoal() {
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private boolean onDuty() {
            return !hasHome || level().isDarkOutside();
        }

        private double targetX() {
            return (onDuty() ? postX : homeX) + 0.5;
        }

        private double targetY() {
            return onDuty() ? postY : homeY;
        }

        private double targetZ() {
            return (onDuty() ? postZ : homeZ) + 0.5;
        }

        private boolean away() {
            return hasPost && distanceToSqr(targetX(), targetY(), targetZ()) > 4.0;
        }

        @Override
        public boolean canUse() {
            if (getTarget() != null || !away()) {
                awaySince = -1;
                return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !getNavigation().isDone();
        }

        @Override
        public void start() {
            double x = targetX();
            double y = targetY();
            double z = targetZ();
            double dx = x - getX();
            double dz = z - getZ();
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (awaySince < 0) {
                awaySince = tickCount;
            }
            boolean ladder = isArcher() && flat < 4.0;
            // Wer nach einer Minute noch nicht angekommen ist, hängt fest und wird hingesetzt.
            if (ladder || tickCount - awaySince > 1200) {
                getNavigation().stop();
                teleportTo(x, y, z);
                awaySince = -1;
                return;
            }
            if (flat > 16.0) {
                getNavigation().moveTo(getX() + dx / flat * 16.0, getY(), getZ() + dz / flat * 16.0, 0.9);
            } else {
                getNavigation().moveTo(x, y, z, 0.9);
            }
        }
    }

    /** Bogenschießen aus dem Stand: Der Turmschütze bleibt auf seinem Turm. */
    private final class ShootGoal extends Goal {
        private int cooldown;

        private ShootGoal() {
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && distanceToSqr(target) < 24.0 * 24.0
                    && getSensing().hasLineOfSight(target);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            getNavigation().stop();
            cooldown = 10;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) {
                return;
            }
            getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (--cooldown > 0) {
                return;
            }
            cooldown = 30;
            Arrow arrow = new Arrow(level(), GuardEntity.this, new ItemStack(Items.ARROW), getMainHandItem());
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            double dy = target.getY() + target.getBbHeight() * 0.4 - arrow.getY();
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (level() instanceof ServerLevel serverLevel) {
                Projectile.spawnProjectileUsingShoot(arrow, serverLevel, new ItemStack(Items.ARROW),
                        dx, dy + flat * 0.12, dz, 1.8f, 3.0f);
            }
            playSound(SoundEvents.ARROW_SHOOT, 1.0f, 1.0f);
        }
    }
}
