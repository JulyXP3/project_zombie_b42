package modcore;

import org.junit.jupiter.api.Test;
import se.krka.kahlua.vm.KahluaTable;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** 2026-12-17: the minimap's 物品 button is fixed and does not follow the Tracking tab. */
class MinimapLayerButtonsTest {
    @Test
    void itemButtonStaysFixedWhenTrackingTabChanges() throws Exception {
        LuaTestRuntime lua = MinimapTestRuntime.create();
        KahluaTable translations = (KahluaTable) lua.environment.rawget("translations");
        translations.rawset("UI_Map_Toggle_LocalPlayer", "我");
        translations.rawset("UI_Map_Toggle_OtherPlayers", "玩家");
        translations.rawset("UI_Map_Toggle_Vehicles", "载具");
        translations.rawset("UI_Map_Toggle_Zombies", "僵尸");
        translations.rawset("UI_Map_Toggle_Items", "物品");
        translations.rawset("UI_Map_MiniMapTitle", "小地图");
        translations.rawset("UI_Map_DrawItems", "显示物品");
        lua.execute("""
                function getMinimapPosX() return -1 end
                function getMinimapPosY() return -1 end
                function getTexture() return nil end
                EtherTheme.getCloseTexture = function() return nil end
                ISPanel.drawTexture = function() end
                ISButton = { new = function(self, x, y, w, h, title, target, onClick)
                    return { x=x, y=y, width=w, height=h, title=title, target=target, onClick=onClick,
                        initialise=function() end, textColor={}, borderColor={}, backgroundColor={},
                        backgroundColorMouseOver={}, setImage=function() end }
                end }
                ISResizeWidget = { new = function() return { initialise=function() end,
                    setVisible=function() end } end }
                itemsOn = false
                EtherItemSearch.isItemsMapEnabled = function() return itemsOn end
                EtherItemSearch.setItemsMapEnabled = function(v) itemsOn = v end
                """);
        lua.resource("modcore/lua/components/ui/UIMovableMiniMap.lua");
        Object[] result = lua.execute("""
                local panel = UIMovableMiniMap:new()
                panel:createChildren()
                local titles = {}
                for i, b in ipairs(panel.toggleButtons) do titles[i] = b.title end
                local itemBtn = panel.toggleButtons[5]
                itemBtn.onClick(panel, itemBtn)
                local on = itemsOn
                EtherItemSearch.mode = "furniture"
                panel:render()
                return #panel.toggleButtons, table.concat(titles, ","), on, itemBtn.title,
                    itemBtn.toggleKey, panel.toggleButtons[5].textColor.r
                """);
        assertArrayEquals(new Object[]{5.0, "我,玩家,载具,僵尸,物品", true, "物品",
                "drawItems", 1.0}, result);
    }
}
