package com.otectus.immersivesmithing.blockentity;

import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.registry.ModBlockEntities;
import com.otectus.immersivesmithing.work.GrindstoneActions;
import com.otectus.immersivesmithing.work.WorkLeases;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The grindstone's station state: the finished piece resting at the wheel, which aspect is being refined, and the smith
 * currently holding an edge to the turning wheel. A pass needs continuous contact for the configured time; the XP and the
 * score change are committed together when it completes ({@link GrindstoneActions#finishPass}), and an interrupted pass
 * costs and gives nothing. Older worlds' grindstones get this block entity the first time they are used; nothing else in
 * the block changes. The piece on the rest belongs to the workshop like a chest's contents: anyone can take it.
 */
public class SmithsGrindstoneBlockEntity extends BlockEntity implements software.bernie.geckolib.animatable.GeoBlockEntity {
    private ItemStack piece = ItemStack.EMPTY;
    @Nullable
    private CompoundTag pieceRaw;
    private boolean efficacy;
    @Nullable
    private UUID contact;
    /** The smith holding the edge, while the pass lasts (never saved). */
    private java.lang.ref.WeakReference<net.minecraft.server.level.ServerPlayer> contactPlayer = new java.lang.ref.WeakReference<>(null);
    private int contactTicks;
    private long lastKeepalive;
    private long clock;
    private int instanceId = new java.util.Random().nextInt();

    // Client presentation only.
    public float wheelAngle;
    public float wheelAngleO;
    private float wheelSpeed;

    public SmithsGrindstoneBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SMITHS_GRINDSTONE.get(), pos, state);
    }

    public ItemStack piece() {
        return piece;
    }

    public boolean hasUnreadablePiece() {
        return pieceRaw != null;
    }

    public boolean efficacy() {
        return efficacy;
    }

    @Nullable
    public UUID contact() {
        return contact;
    }

    public int contactTicks() {
        return contactTicks;
    }

    public long clock() {
        return clock;
    }

    public int instanceId() {
        return instanceId;
    }

    public int passTicks() {
        return ServerConfig.get(ServerConfig.GRINDSTONE_PASS_TICKS);
    }

    public void setPiece(ItemStack stack) {
        piece = stack;
        pieceRaw = null;
        stopContact();
        sync();
    }

    public ItemStack takePiece() {
        ItemStack out = piece;
        piece = ItemStack.EMPTY;
        pieceRaw = null;
        stopContact();
        sync();
        return out;
    }

    /** The piece was changed in place (a completed pass): resync it. */
    public void pieceChanged() {
        sync();
    }

    public void setEfficacy(boolean efficacy) {
        if (this.efficacy == efficacy) return;
        this.efficacy = efficacy;
        stopContact();
        sync();
    }

    /** Starts or continues holding the edge to the wheel. A different smith cannot take over a pass in progress. */
    public boolean holdContact(net.minecraft.server.level.ServerPlayer smith) {
        if (contact != null && !contact.equals(smith.getUUID())) return false;
        if (contact == null) {
            contact = smith.getUUID();
            contactTicks = 0;
            sync();
        }
        contactPlayer = new java.lang.ref.WeakReference<>(smith);
        lastKeepalive = clock;
        return true;
    }

    @Nullable
    public net.minecraft.server.level.ServerPlayer contactPlayer() {
        net.minecraft.server.level.ServerPlayer player = contactPlayer.get();
        return player != null && player.getUUID().equals(contact) ? player : null;
    }

    public void stopContact() {
        boolean had = contact != null;
        contact = null;
        contactTicks = 0;
        if (had) sync();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SmithsGrindstoneBlockEntity be) {
        be.clock++;
        if (be.contact == null) return;
        if (be.piece.isEmpty() || be.clock - be.lastKeepalive > 10) {
            be.stopContact();
            return;
        }
        be.contactTicks++;
        if (be.contactTicks % 4 == 0) GrindstoneActions.contactEffects((ServerLevel) level, be);
        if (be.contactTicks >= be.passTicks()) GrindstoneActions.finishPass((ServerLevel) level, be);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SmithsGrindstoneBlockEntity be) {
        be.clock++;
        be.wheelAngleO = be.wheelAngle;
        float target = be.contact != null ? 24F : 0F;
        be.wheelSpeed += (target - be.wheelSpeed) * 0.15F;
        be.wheelAngle = (be.wheelAngle + be.wheelSpeed) % 360F;
        if (be.contact != null) be.contactTicks++;
    }

    public void dropContents() {
        if (level == null || piece.isEmpty()) return;
        Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, piece);
        piece = ItemStack.EMPTY;
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null && !level.isClientSide) WorkLeases.onStationGone(level, worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!piece.isEmpty()) tag.put("Piece", piece.save(registries));
        else if (pieceRaw != null) tag.put("Piece", pieceRaw.copy());
        tag.putBoolean("Efficacy", efficacy);
        tag.putLong("Clock", clock);
        tag.putInt("Instance", instanceId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pieceRaw = null;
        if (tag.contains("Piece", Tag.TAG_COMPOUND)) {
            CompoundTag pieceTag = tag.getCompound("Piece");
            piece = ItemStack.parseOptional(registries, pieceTag);
            String id = pieceTag.getString("id");
            if (piece.isEmpty() && !id.isEmpty() && !"minecraft:air".equals(id)) {
                pieceRaw = pieceTag.copy();
            }
        } else {
            piece = ItemStack.EMPTY;
        }
        efficacy = tag.getBoolean("Efficacy");
        clock = Math.max(0, tag.getLong("Clock"));
        if (tag.contains("Instance", Tag.TAG_INT)) instanceId = tag.getInt("Instance");
        contact = tag.hasUUID("Contact") ? tag.getUUID("Contact") : null;
        contactTicks = tag.getInt("ContactTicks");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        if (contact != null) tag.putUUID("Contact", contact);
        tag.putInt("ContactTicks", contactTicks);
        tag.putBoolean("Occupied", !piece.isEmpty() || pieceRaw != null);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        CompoundTag tag = packet.getTag();
        loadAdditional(tag != null ? tag : new CompoundTag(), registries);
    }

    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ---------------------------------------------------------------- GeckoLib (presentation only)

    private final software.bernie.geckolib.animatable.instance.AnimatableInstanceCache geoCache =
            software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);

    /**
     * One idle controller: the {@code client.presentation.geo} rig sets the assembly's bones itself, every frame, from this
     * block entity's synchronised state ({@code GeoClip}), so nothing here is ever triggered and nothing is saved.
     */
    @Override
    public void registerControllers(software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new software.bernie.geckolib.animation.AnimationController<>(this, "presentation", 0,
                state -> software.bernie.geckolib.animation.PlayState.STOP));
    }

    @Override
    public software.bernie.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** The station's own clock: paused with the game, and advanced by a tutorial's scene in a demonstration level. */
    @Override
    public double getTick(Object blockEntity) {
        return clock;
    }
}
