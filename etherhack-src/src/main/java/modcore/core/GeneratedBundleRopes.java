package modcore.core;

import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.vm.KahluaTable;

public final class GeneratedBundleRopes {
    private GeneratedBundleRopes() {}

    public static KahluaTable defaultRopeItems(String type) {
        int count = ropeCount(type);
        if (count == 0) return null;
        KahluaTable result = J2SEPlatform.getInstance().newTable();
        for (int i = 0; i < count; i++) result.rawset(i, "Base.Rope");
        return result;
    }

    private static int ropeCount(String type) {
        if (type == null) return 0;
        return switch (type) {
            case "Base.LogStacks2", "Base.LogStacks3", "Base.LogStacks4" -> 2;
            case "Base.FirewoodBundle" -> 1;
            default -> 0;
        };
    }
}
