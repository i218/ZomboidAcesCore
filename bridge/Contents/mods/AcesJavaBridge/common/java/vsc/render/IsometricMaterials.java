package vsc.render;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import se.krka.kahlua.integration.annotations.LuaMethod;
import zombie.core.skinnedmodel.model.Model;
import zombie.core.skinnedmodel.model.ModelInstanceRenderData;
import zombie.core.skinnedmodel.shader.Shader;
import zombie.core.skinnedmodel.shader.ShaderManager;

/** Opt-in Core materials for static vehicle models drawn by the built-in renderer. */
public final class IsometricMaterials {
    private static final ConcurrentMap<String, String> MATERIALS = new ConcurrentHashMap<>();

    private IsometricMaterials() {}

    @LuaMethod(name = "VSCRegisterIsometricMaterial", global = true)
    public static void register(String model, String material) {
        if (model == null || model.indexOf('.') < 1 || material == null
                || !material.matches("vsc_[a-z0-9_]+") || material.startsWith("vsc_iso_")) return;
        MATERIALS.put(model, material);
    }

    public static Shader begin(Model model, ModelInstanceRenderData data) {
        if (!model.isStatic || data == null || data.tex == null || data.modelInstance == null
                || data.modelInstance.modelScript == null || model.effect == null) return null;
        String key = data.modelInstance.modelScript.getFullType();
        String material = key == null ? null : MATERIALS.get(key);
        if (material == null || material.equals(model.effect.getName())) return null;
        try {
            Shader candidate = ShaderManager.instance.getOrCreateShader(material, true, false);
            if (candidate == null || candidate.getShaderProgram().getShaderID() == 0) return null;
            Shader previous = model.effect;
            model.effect = candidate;
            return previous;
        } catch (RuntimeException failure) {
            return null;
        }
    }
}
