package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.util.CappedConcurrentQueue;

@Patch(className="zombie.util.CappedConcurrentQueue",methodName="poll",strictMatch=true)
public final class PatchAircraftChunkPoll {
    @Patch.OnEnter(skipOn=true)
    public static boolean enter(@Patch.This CappedConcurrentQueue<?> queue) {
        return AircraftChunkPacing.defer(queue);
    }
}
