package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.core.skinnedmodel.model.Model;
import zombie.core.skinnedmodel.model.ModelInstanceRenderData;
import zombie.core.skinnedmodel.shader.Shader;

@Patch(className = "zombie.core.skinnedmodel.model.Model", methodName = "DrawVehicle", strictMatch = true)
public final class PatchIsometricMaterials {
    @Patch.OnEnter
    public static void enter(@Patch.This Model model, @Patch.Argument(1) ModelInstanceRenderData data,
                             @Patch.Local("vscOriginalMaterial") Shader previous) {
        previous = IsometricMaterials.begin(model, data);
    }

    @Patch.OnExit(onThrowable = Throwable.class)
    public static void exit(@Patch.This Model model, @Patch.Local("vscOriginalMaterial") Shader previous) {
        if (previous != null) model.effect = previous;
    }
}
