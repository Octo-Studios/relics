package it.hurts.sskirillss.relics.entities;

import it.hurts.sskirillss.relics.init.RelicsMobEffects;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.S2CSetEntityMotion;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ShockwaveBlockEntity extends Projectile {
    private static final EntityDataAccessor<BlockState> BLOCK_STATE = SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<BlockPos> CENTER = SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Float> DAMAGE = SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> STUN = SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> KNOCKBACK = SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.FLOAT);

    @Getter
    @Setter
    private ItemStack stack = ItemStack.EMPTY;

    public BlockState getBlockState() {
        return this.getEntityData().get(BLOCK_STATE);
    }

    public void setBlockState(BlockState state) {
        this.getEntityData().set(BLOCK_STATE, state);
    }

    public BlockPos getCenter() {
        return this.getEntityData().get(CENTER);
    }

    public void setCenter(BlockPos center) {
        this.getEntityData().set(CENTER, center);
    }

    public float getDamage() {
        return this.getEntityData().get(DAMAGE);
    }

    public void setDamage(float damage) {
        this.getEntityData().set(DAMAGE, damage);
    }

    public int getStun() {
        return this.getEntityData().get(STUN);
    }

    public void setStun(int stun) {
        this.getEntityData().set(STUN, stun);
    }

    public float getKnockback() {
        return this.getEntityData().get(KNOCKBACK);
    }

    public void setKnockback(float knockback) {
        this.getEntityData().set(KNOCKBACK, knockback);
    }

    public ShockwaveBlockEntity(EntityType<? extends ShockwaveBlockEntity> pEntityType, Level level) {
        super(pEntityType, level);

        this.noPhysics = true;
    }

    @Override
    public void tick() {
        super.tick();

        this.setDeltaMovement(this.getDeltaMovement().add(0.0D, -0.075D, 0.0D));

        this.move(MoverType.SELF, this.getDeltaMovement());

        if (this.tickCount >= 20)
            this.discard();

        if (!this.level().isClientSide())
            processTargets();
    }

    public void processTargets() {
        var level = this.level();
        var center = this.getCenter().getCenter();

        var owner = this.getOwner();

        for (var entity : level.getEntitiesOfClass(Entity.class, this.getBoundingBox(), entity -> !(entity instanceof ShockwaveBlockEntity) && (owner == null || !owner.getStringUUID().equals(entity.getStringUUID())))) {
            var motion = entity.position().add(0F, 1F, 0F).subtract(center).normalize().scale(this.getKnockback());

            if (entity instanceof LivingEntity livingEntity) {
                if (!(owner instanceof LivingEntity livingOwner) || !TargetingUtils.canHarm(livingOwner, livingEntity, this.getStack(), "bounce"))
                    continue;

                if (entity instanceof ServerPlayer player)
                    NetworkHandler.sendToClient(new S2CSetEntityMotion(entity.getId(), motion.toVector3f()), player);
                else
                    entity.setDeltaMovement(motion);

                var damage = this.getDamage();

                if (TargetingUtils.hurtEnemy(livingEntity, level.damageSources().explosion(livingOwner, this), damage, this.getStack(), "bounce")) {
                    var stun = this.getStun();

                    if (stun > 0)
                        TargetingUtils.addHarmfulEffect(livingEntity, new MobEffectInstance(RelicsMobEffects.STUN, stun, 0, false, false), livingOwner, this.getStack(), "bounce");
                }
            } else {
                entity.setDeltaMovement(motion);
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK_STATE, Blocks.AIR.defaultBlockState());
        builder.define(CENTER, BlockPos.ZERO);
        builder.define(DAMAGE, 0F);
        builder.define(STUN, 0);
        builder.define(KNOCKBACK, 0F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);

        this.setStack(ItemStack.parseOptional(this.registryAccess(), tag.getCompound("stack")));
        this.setBlockState(NbtUtils.readBlockState(this.getCommandSenderWorld().holderLookup(Registries.BLOCK), tag.getCompound("block_state")));
        this.setCenter(NbtUtils.readBlockPos(tag, "center").orElse(BlockPos.ZERO));
        this.setDamage(tag.getFloat("damage"));
        this.setStun(tag.getInt("stun"));
        this.setKnockback(tag.getFloat("knockback"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);

        tag.put("stack", this.getStack().saveOptional(this.registryAccess()));
        tag.put("block_state", NbtUtils.writeBlockState(this.getBlockState()));
        tag.put("center", NbtUtils.writeBlockPos(this.getCenter()));
        tag.putFloat("damage", this.getDamage());
        tag.putInt("stun", this.getStun());
        tag.putFloat("knockback", this.getKnockback());
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }
}
