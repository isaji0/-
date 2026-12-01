package com.jhelper.entity;

import com.jhelper.logic.JBrain;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/** J — огромный помощник. */
public class JEntity extends PathfinderMob implements GeoEntity {

    private static final EntityDataAccessor<String> DATA_ANIM =
            SynchedEntityData.defineId(JEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_FACE =
            SynchedEntityData.defineId(JEntity.class, EntityDataSerializers.STRING);

    private static final java.util.Set<String> FACES = java.util.Set.of(
            "neutral", "angry", "surprised", "one_eye", "zigzag", "eye_mouth");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private final JBrain jBrain = new JBrain();
    private final SimpleContainer inventory = new SimpleContainer(10);

    private UUID masterId;
    private boolean following;
    private boolean guarding;
    private boolean sitting;
    private int eatTicks;
    private int faceTicks;

    public JEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true));
        this.goalSelector.addGoal(2, new FollowMasterGoal(this, 1.1, 6.0F, 3.0F));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1,
                new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false, e -> this.guarding));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ANIM, "");
        this.entityData.define(DATA_FACE, "neutral");
    }

    // ---------- состояние для других классов ----------

    public JBrain getJBrain() { return jBrain; }
    public boolean isFollowing() { return following; }
    public String getAnimName() { return this.entityData.get(DATA_ANIM); }
    public String getFace() { return this.entityData.get(DATA_FACE); }

    public Player getMaster() {
        if (masterId == null) return null;
        return this.level().getPlayerByUUID(masterId);
    }

    /** Когда J чем-то занят (ест, лежит, сидит, капризничает), он не ходит. */
    public boolean isLocked() { return !computeAnim().isEmpty(); }

    private String computeAnim() {
        if (eatTicks > 0) return "eat";
        if (jBrain.hunger >= 100) return "starve";
        if (jBrain.stress >= 100) return "tantrum";
        if (sitting) return "afk";
        return "";
    }

    private void setFace(String face, int ticks) {
        if (!FACES.contains(face)) face = "neutral";
        this.entityData.set(DATA_FACE, face);
        this.faceTicks = ticks;
    }

    // ---------- общение ----------

    private void say(ServerPlayer player, JBrain.Reaction r) {
        setFace(r.emotion(), 100);
        if (!r.line().isEmpty()) {
            player.sendSystemMessage(Component.literal("<J> " + r.line()));
        }
    }

    /** Сообщение игрока из чата. */
    public void hear(ServerPlayer player, String text) {
        JBrain.Reaction r = jBrain.hear(text);
        if (r == null) return;

        switch (r.action()) {
            case "follow" -> { masterId = player.getUUID(); following = true; guarding = false; sitting = false; }
            case "guard" -> { masterId = player.getUUID(); following = true; guarding = true; sitting = false; }
            case "stay" -> { following = false; guarding = false; sitting = false; }
            case "sit" -> { following = false; guarding = false; sitting = true; }
            case "eat" -> { eatFromInventory(player); return; }
            default -> { }
        }
        say(player, r);
    }

    private void eatFromInventory(ServerPlayer player) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEdible()) {
                FoodProperties food = stack.getFoodProperties(this);
                int nutrition = food != null ? food.getNutrition() : 2;
                jBrain.feed(nutrition * 6);
                stack.shrink(1);
                eatTicks = 60;
                say(player, jBrain.say("ate", "eat", "eat"));
                return;
            }
        }
        say(player, jBrain.say("no_food", "none", "idle"));
    }

    // ---------- клик по J ----------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) return super.mobInteract(player, hand);
        if (this.level().isClientSide) return InteractionResult.SUCCESS;

        if (held.isEdible() && jBrain.hunger >= 25) {
            FoodProperties food = held.getFoodProperties(this);
            int nutrition = food != null ? food.getNutrition() : 2;
            jBrain.feed(nutrition * 6);
            if (!player.getAbilities().instabuild) held.shrink(1);
            eatTicks = 60;
            if (player instanceof ServerPlayer sp) say(sp, jBrain.say("ate", "eat", "eat"));
            return InteractionResult.CONSUME;
        }

        ItemStack one = held.copy();
        one.setCount(1);
        ItemStack left = inventory.addItem(one);
        if (left.isEmpty()) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            if (player instanceof ServerPlayer sp) say(sp, jBrain.say("took", "none", "idle"));
        } else if (player instanceof ServerPlayer sp) {
            say(sp, jBrain.say("full", "none", "idle"));
        }
        return InteractionResult.CONSUME;
    }

    // ---------- каждый тик ----------

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) return;

        if (eatTicks > 0) eatTicks--;
        if (faceTicks > 0 && --faceTicks == 0) this.entityData.set(DATA_FACE, "neutral");

        if (this.tickCount % 1200 == 0) jBrain.minutePassed();

        String anim = computeAnim();
        if (!anim.equals(getAnimName())) this.entityData.set(DATA_ANIM, anim);

        if (!anim.isEmpty()) {
            this.getNavigation().stop();
            if (anim.equals("tantrum") && this.tickCount % 10 == 0) trampleCrops();
        }
    }

    /** Стресс 100%: J топчет грядки. */
    private void trampleCrops() {
        BlockPos base = this.blockPosition();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos p = base.offset(dx, dy, dz);
                    if (this.level().getBlockState(p).is(BlockTags.CROPS)) {
                        this.level().destroyBlock(p, true);
                    }
                }
            }
        }
    }

    // ---------- сохранение ----------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("JHunger", jBrain.hunger);
        tag.putInt("JStress", jBrain.stress);
        tag.putInt("JQuiet", jBrain.quiet);
        tag.putBoolean("JFollowing", following);
        tag.putBoolean("JGuarding", guarding);
        tag.putBoolean("JSitting", sitting);
        if (masterId != null) tag.putUUID("JMaster", masterId);
        tag.put("JInventory", inventory.createTag());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        jBrain.hunger = tag.getInt("JHunger");
        jBrain.stress = tag.getInt("JStress");
        jBrain.quiet = tag.getInt("JQuiet");
        following = tag.getBoolean("JFollowing");
        guarding = tag.getBoolean("JGuarding");
        sitting = tag.getBoolean("JSitting");
        if (tag.hasUUID("JMaster")) masterId = tag.getUUID("JMaster");
        inventory.fromTag(tag.getList("JInventory", Tag.TAG_COMPOUND));
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) this.spawnAtLocation(stack);
        }
    }

    // ---------- анимации GeckoLib ----------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, this::predicate));
    }

    private PlayState predicate(AnimationState<JEntity> state) {
        String a = getAnimName();
        if (a.isEmpty()) {
            if (state.isMoving()) {
                if (this.isInWaterOrBubble()) a = "swim";
                else a = this.getDeltaMovement().horizontalDistanceSqr() > 0.03 ? "run" : "walk";
            } else {
                a = "idle";
            }
        }
        return state.setAndContinue(RawAnimation.begin().thenLoop("animation.helper." + a));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
