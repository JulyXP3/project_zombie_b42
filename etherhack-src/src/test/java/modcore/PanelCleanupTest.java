package modcore;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class PanelCleanupTest {
    @ParameterizedTest
    @ValueSource(ints = {440, 578, 800})
    void lootPanelKeepsCountAndActionsWithinTheRemainingSpawnSection(int width) throws Exception {
        LuaTestRuntime lua = LuaPanelRuntime.create();
        lua.resource("modcore/lua/components/panels/EtherLootRollPanel.lua");
        Object[] result = lua.execute("""
                local panel = EtherLootRollPanel:new(0, 0, %d, 650)
                panel:createChildren()
                return panel.countBox.visible ~= false, panel.countBox.editable ~= false,
                    panel.countBox.x + panel.countBox.width <= panel.width - 28,
                    panel.datas.y + panel.datas.height < panel.spawnBtn.y,
                    panel.spawnBtn.y + panel.spawnBtn.height <= panel.height - 28
                """.formatted(width));
        assertArrayEquals(new Object[]{true, true, true, true, true}, result);
    }

    @Test
    void lootSpawnUsesTheSelectedItemAndEnteredCount() throws Exception {
        LuaTestRuntime lua = LuaPanelRuntime.create();
        lua.resource("modcore/lua/components/panels/EtherLootRollPanel.lua");
        Object[] result = lua.execute("""
                EtherBoxPoison.trigger = function(item, count) sentItem, sentCount = item, count end
                local panel = EtherLootRollPanel:new(0, 0, 800, 650)
                panel:createChildren()
                panel.datas:addItem("Apple", { getFullName = function() return "Base.Apple" end })
                panel.datas.selected = 1
                panel.countBox.text = "7"
                panel.spawnBtn.callback()
                return sentItem, sentCount
                """);
        assertArrayEquals(new Object[]{"Base.Apple", 7.0}, result);
    }

    @Test
    void lootSpawnWithoutASelectionDoesNotStartPreparation() throws Exception {
        LuaTestRuntime lua = LuaPanelRuntime.create();
        lua.resource("modcore/lua/components/panels/EtherLootRollPanel.lua");
        Object[] result = lua.execute("""
                calls = 0
                EtherBoxPoison.trigger = function() calls = calls + 1 end
                local panel = EtherLootRollPanel:new(0, 0, 800, 650)
                panel:createChildren()
                panel.spawnBtn.callback()
                return calls
                """);
        assertArrayEquals(new Object[]{0.0}, result);
    }
}
