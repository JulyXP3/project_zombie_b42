package modcore.core;

import modcore.radar.ItemScanRuntime;
import modcore.utils.VehicleUtils;
import se.krka.kahlua.integration.annotations.LuaMethod;
import se.krka.kahlua.vm.KahluaTable;
import zombie.Lua.LuaManager;
import zombie.iso.IsoCell;
import zombie.iso.IsoWorld;
import zombie.scripting.ScriptManager;
import zombie.scripting.objects.VehicleScript;
import zombie.vehicles.BaseVehicle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

public final class VehicleTrackAPI {
    private VehicleTrackAPI() {}

    private record Model(String key, String name, String lowerName, StringJoiner ids) {}

    private static KahluaTable catalog() {
        Map<String, Model> models = new HashMap<>();
        for (VehicleScript script : ScriptManager.instance.getAllVehicleScripts()) {
            String id = script.getFullName();
            if (VehicleUtils.isWreckScript(id)) continue;
            String key = VehicleUtils.modelKey(script);
            Model model = models.computeIfAbsent(key, k -> {
                String name = VehicleUtils.modelLabel(k, id);
                return new Model(k, name, name.toLowerCase(Locale.ROOT), new StringJoiner("\n").add(k.toLowerCase(Locale.ROOT)));
            });
            if (!id.equals(key)) model.ids().add(id.toLowerCase(Locale.ROOT));
        }
        var sorted = new ArrayList<>(models.values());
        sorted.sort(Comparator.comparing(Model::lowerName).thenComparing(Model::key));
        KahluaTable rows = LuaManager.platform.newTable();
        for (int i = 0; i < sorted.size(); i++) {
            Model model = sorted.get(i);
            KahluaTable row = LuaManager.platform.newTable();
            row.rawset("key", model.key());
            row.rawset("name", model.name());
            row.rawset("lname", model.lowerName());
            row.rawset("lfid", model.ids().toString());
            rows.rawset((double) (i + 1), row);
        }
        return rows;
    }

    @LuaMethod(name="vehicleTrackCollect", global=true)
    public static void collect(KahluaTable frame, KahluaTable targets, int layerMode, boolean withCatalog,
                               double px, double py, double pz) {
        if (withCatalog) frame.rawset("rows", catalog());
        if (targets == null) return;
        KahluaTable hits = LuaManager.platform.newTable();
        frame.rawset("hits", hits);
        IsoCell cell = IsoWorld.instance.getCell();
        if (cell == null) return;

        long layerWindow = ItemScanRuntime.layerWindowFor(pz, layerMode);
        int hitCount = 0;
        for (BaseVehicle v : new ArrayList<>(cell.getVehicles())) {
            if (v == null || VehicleUtils.isWreck(v)) continue;
            double x = v.getX(), y = v.getY(), height = v.getZ();
            int z = (int) Math.floor(height);
            if (layerWindow != -1L && (z < -32 || z > 31 || (layerWindow & (1L << (z + 32))) == 0)) continue;
            String key = VehicleUtils.modelKey(v);
            if (key == null || key.isEmpty() || !Boolean.TRUE.equals(targets.rawget(key))) continue;
            KahluaTable hit = LuaManager.platform.newTable();
            hit.rawset("key", key);
            hit.rawset("name", VehicleUtils.modelLabel(key, v.getScriptName()));
            hit.rawset("x", x);
            hit.rawset("y", y);
            hit.rawset("z", height);
            hits.rawset((double) ++hitCount, hit);
        }
    }
}
