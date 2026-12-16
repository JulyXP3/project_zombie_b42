package modcore;

import modcore.core.GeneratedBundleRopes;
import org.junit.jupiter.api.Test;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.vm.KahluaTable;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeneratedBundleRopesTest {
    @Test
    void logStacksReturnTwoRopes() {
        for (String type : List.of("Base.LogStacks2", "Base.LogStacks3", "Base.LogStacks4")) {
            assertEquals(List.of("Base.Rope", "Base.Rope"),
                    values(GeneratedBundleRopes.defaultRopeItems(type)));
        }
    }

    @Test
    void firewoodReturnsOneRope() {
        assertEquals(List.of("Base.Rope"),
                values(GeneratedBundleRopes.defaultRopeItems("Base.FirewoodBundle")));
    }

    @Test
    void unsupportedItemsHaveNoDefaultMaterials() {
        assertNull(GeneratedBundleRopes.defaultRopeItems("Base.BoxOfJars"));
        assertNull(GeneratedBundleRopes.defaultRopeItems(null));
    }

    @Test
    void modifyingOnePreparationDoesNotChangeLaterDefaults() {
        KahluaTable first = GeneratedBundleRopes.defaultRopeItems("Base.LogStacks2");
        first.rawset(0, "Base.SheetRope");
        assertEquals(List.of("Base.Rope", "Base.Rope"),
                values(GeneratedBundleRopes.defaultRopeItems("Base.LogStacks2")));
    }

    static KahluaTable table() { return J2SEPlatform.getInstance().newTable(); }

    static List<String> values(Object value) {
        assertInstanceOf(KahluaTable.class, value);
        List<String> out = new ArrayList<>();
        var it = ((KahluaTable) value).iterator();
        while (it.advance()) out.add((String) it.getValue());
        return out;
    }
}
