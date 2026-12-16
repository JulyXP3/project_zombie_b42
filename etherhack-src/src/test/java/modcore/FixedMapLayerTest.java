package modcore;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** 2026-12-17: the map's 显示物品 layer is fixed and does not follow the Tracking tab. */
class FixedMapLayerTest {
    @Test
    void itemLayerKeepsScanningWhileVehicleTabIsShowing() throws Exception {
        Object[] result = ItemSearchTestRuntime.create("""
                function vehicleTrackCollect(frame) frame.hits = {} end
                """).execute("""
                local sq=square(100,100,0)
                sq.world={floorObject(100,100,0,item("Base.Axe"))}
                EtherItemSearch.startScan({["Base.Axe"]=true},true,nil);finish()
                local before=#(EtherItemSearch.itemResults or {})
                local switched=EtherItemSearch.setMode("vehicles")
                local afterSwitch=EtherItemSearch.results==nil
                EtherItemSearch.itemResults=nil
                EtherItemSearch.setItemsMapEnabled(true)
                local n=0
                while EtherItemSearch.itemResults==nil and n<3000 do
                    Events.OnPlayerUpdate.fire(player); n=n+1
                end
                local count=0
                for _,p in ipairs(EtherItemSearch.itemResults or {}) do
                    if p.x==100 and p.y==100 then count=count+1 end
                end
                return before,switched,afterSwitch,count,EtherItemSearch.results==nil,
                    EtherItemSearch.isItemsMapEnabled(),EtherItemSearch.mode
                """);
        assertArrayEquals(new Object[]{1.0,true,true,1.0,true,true,"vehicles"}, result);
    }

    @Test
    void itemLayerKeepsScanningWhileFurnitureTabIsShowing() throws Exception {
        Object[] result = ItemSearchTestRuntime.create("""
                function furnitureTrackingAvailable() return true end
                """).execute("""
                local sq=square(100,100,0)
                sq.world={floorObject(100,100,0,item("Base.Axe"))}
                EtherItemSearch.startScan({["Base.Axe"]=true},true,nil);finish()
                local before=#(EtherItemSearch.itemResults or {})
                local switched=EtherItemSearch.setMode("furniture")
                local afterSwitch=EtherItemSearch.results==nil
                EtherItemSearch.itemResults=nil
                EtherItemSearch.setItemsMapEnabled(true)
                local n=0
                while EtherItemSearch.itemResults==nil and n<3000 do
                    Events.OnPlayerUpdate.fire(player); n=n+1
                end
                return before,switched,afterSwitch,#(EtherItemSearch.itemResults or {}),
                    EtherItemSearch.results==nil,EtherItemSearch.isItemsMapEnabled(),EtherItemSearch.mode
                """);
        assertArrayEquals(new Object[]{1.0,true,true,1.0,true,true,"furniture"}, result);
    }
}
