/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  zombie.core.Core
 *  zombie.iso.IsoCamera
 *  zombie.iso.IsoUtils
 *  zombie.vehicles.BaseVehicle
 */
package modcore.utils;

import zombie.core.Core;
import zombie.core.Translator;
import zombie.iso.IsoCamera;
import zombie.iso.IsoUtils;
import zombie.scripting.ScriptManager;
import zombie.scripting.objects.VehicleScript;
import zombie.vehicles.BaseVehicle;

import java.util.Locale;

public class VehicleUtils {
    /** 残骸判定: 脚本名含 Burnt / Smashed (与游戏 isBurntOrSmashed 同口径, 不区分大小写以覆盖 mod 命名); 空名不算。 */
    public static boolean isWreck(BaseVehicle vehicle) {
        return isWreckScript(vehicle.getScriptName());
    }

    public static boolean isWreckScript(String scriptId) {
        if (scriptId == null) return false;
        String lower = scriptId.toLowerCase(Locale.ROOT);
        // 与游戏 isBurnt/isSmashed 同口径: 脚本标识含 Burnt/Smashed (大小写不敏感)。
        return lower.contains("burnt") || lower.contains("smashed");
    }

    public static String modelKey(BaseVehicle vehicle) {
        VehicleScript script = vehicle.getScript();
        return script == null ? vehicle.getScriptName() : modelKey(script);
    }

    public static String modelKey(VehicleScript script) {
        String scriptId = script.getFullName();
        String model = script.getCarModelName();
        if (model == null || model.isBlank()) return scriptId;
        model = model.trim();
        int dot = model.indexOf('.');
        if (dot == 0 || dot == model.length() - 1) return scriptId;
        String target = dot >= 0 ? model : scriptId.substring(0, scriptId.lastIndexOf('.') + 1) + model;
        VehicleScript resolved = ScriptManager.instance.getVehicle(target);
        return resolved != null && target.equals(resolved.getFullName()) && !isWreckScript(target) ? target : scriptId;
    }

    /** 车辆显示名: 游戏同款 IGUI_VehicleName+车型名, 缺翻译回退车型名。 */
    public static String modelLabel(String carName) {
        if (carName == null || carName.isEmpty()) return "";
        String name = Translator.getTextOrNull("IGUI_VehicleName" + carName);
        return name == null || name.isEmpty() ? carName : name;
    }

    /** 车型键对应的显示名: 取键脚本的车型名 (无则脚本短名), 再查译名。 */
    public static String modelLabel(String key, String fallbackScriptName) {
        VehicleScript script = ScriptManager.instance == null ? null : ScriptManager.instance.getVehicle(key);
        String carName = script == null ? null : script.getCarModelName();
        if (carName == null && script != null) carName = script.getName();
        if (carName == null) carName = fallbackScriptName;
        return modelLabel(carName);
    }
    public static float getScreenPositionX(BaseVehicle var0) {
        int var1 = IsoCamera.frameState.playerIndex;
        float var2 = IsoUtils.XToScreen((float)var0.getX(), (float)var0.getY(), (float)var0.getZ(), (int)0);
        float var3 = Core.getInstance().getZoom(var1);
        var2 -= IsoCamera.getOffX();
        return var2 /= var3;
    }

    public static float getScreenPositionY(BaseVehicle var0) {
        int var1 = IsoCamera.frameState.playerIndex;
        float var2 = IsoUtils.YToScreen((float)var0.getX(), (float)var0.getY(), (float)var0.getZ(), (int)0);
        float var3 = Core.getInstance().getZoom(var1);
        var2 -= IsoCamera.getOffY();
        var2 -= (float)(128 / (2 / Core.getTileScale()));
        return var2 /= var3;
    }
}
