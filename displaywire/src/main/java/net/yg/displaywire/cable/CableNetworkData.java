package net.yg.displaywire.cable;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** 线缆图的存档载体。数据名与第三方线缆模组不同，互不干扰。 */
public final class CableNetworkData extends SavedData {
    private static final String DATA_NAME = "displaywire_cable";

    private final CableNetworkManager manager = new CableNetworkManager(this::setDirty);

    public static SavedData.Factory<CableNetworkData> factory() {
        return new SavedData.Factory<>(CableNetworkData::new, CableNetworkData::load);
    }

    public static CableNetworkManager get(final ServerLevel level) {
        final CableNetworkData data = level.getDataStorage().computeIfAbsent(factory(), DATA_NAME);
        return data.manager;
    }

    private static CableNetworkData load(final CompoundTag tag, final HolderLookup.Provider registries) {
        final CableNetworkData data = new CableNetworkData();
        data.manager.load(tag);
        return data;
    }

    @Override
    public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries) {
        final CompoundTag saved = manager.save();
        tag.merge(saved);
        return tag;
    }
}
