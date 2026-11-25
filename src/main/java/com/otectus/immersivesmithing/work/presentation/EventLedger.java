package com.otectus.immersivesmithing.work.presentation;

import com.otectus.immersivesmithing.network.packet.WorkEventPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The client's record of station events already presented, so a repeated delivery of one event never plays twice. The key
 * is the event's identity, never the acting client's sequence number: the dimension, the station and its instance, the
 * piece concerned and the server's serial. Different events of one action (a blow's {@code STRIKE} and {@code SHAPED}, a
 * fitting's {@code FIT} and {@code COMPLETE}) have different serials and are both kept. Bounded: the oldest identities are
 * forgotten first, and an event that old is expired anyway. Pure data, so the GameTests exercise the same class.
 */
public final class EventLedger {
    public record Key(ResourceLocation dimension, BlockPos pos, int instance, int piece, long serial) {
        public static Key of(WorkEventPacket event) {
            return new Key(event.dimension(), event.pos(), event.instance(), event.piece(), event.serial());
        }
    }

    private final int capacity;
    private final LinkedHashMap<Key, Boolean> seen;

    public EventLedger(int capacity) {
        this.capacity = Math.max(8, capacity);
        this.seen = new LinkedHashMap<>(64, 0.75F, false) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Key, Boolean> eldest) {
                return size() > EventLedger.this.capacity;
            }
        };
    }

    /** True the first time an event is offered, false for any repeat of the same event. */
    public synchronized boolean accept(WorkEventPacket event) {
        return seen.put(Key.of(event), Boolean.TRUE) == null;
    }

    public synchronized boolean contains(WorkEventPacket event) {
        return seen.containsKey(Key.of(event));
    }

    public synchronized int size() {
        return seen.size();
    }

    public int capacity() {
        return capacity;
    }

    /** Leaving a world, or the server's run: serials start again, so the record must too. */
    public synchronized void clear() {
        seen.clear();
    }
}
