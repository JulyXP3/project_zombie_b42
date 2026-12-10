package modcore;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** Exercises the production panel and production scan service together in Kahlua. */
class RadarPanelStatusTest {
    // ---- 新的目标语义: 勾选任一显示 = 追踪清单全部物品, 不再有第三个开关 ----

    @Test
    void watchTrackingButtonIsRemoved() throws Exception {
        Object[] result = runtime().execute("""
                return panel.watchCb == nil, EtherRadarPanel.onWatchToggled == nil,
                    EtherRadarPanel.startWatchTracking == nil, EtherRadarPanel.stopWatchTracking == nil
                """);
        assertArrayEquals(new Object[]{true,true,true,true},result);
    }

    @Test
    void listDrivesTargetsWhenOneDisplayIsEnabled() throws Exception {
        Object[] result = runtime().execute("""
                square(100,100,0).world={floorObject(100,100,0,item("Base.Axe")),
                                         floorObject(100,100,0,item("Base.Plank"))}
                UIMap.drawItems=false; UIMap.drawItemEsp=false
                panel:onEspToggled(true); finish()
                local axe,plank=0,0
                for _,p in ipairs(EtherItemSearch.results or {}) do
                    if p.name=="Base.Axe" then axe=p.count end
                    if p.name=="Base.Plank" then plank=p.count end
                end
                return axe,plank,UIMap.drawItems,UIMap.drawItemEsp,#EtherItemSearch.results
                """);
        assertArrayEquals(new Object[]{1.0,0.0,false,true,1.0},result);
    }

    @Test
    void selectedRowNoLongerOverridesNonEmptyList() throws Exception {
        Object[] result = runtime().execute("""
                square(100,100,0).world={floorObject(100,100,0,item("Base.Axe")),
                                         floorObject(100,100,0,item("Base.Plank"))}
                panel.datas.items={ {item={getFullName=function() return "Base.Axe" end}},
                                    {item={getFullName=function() return "Base.Plank" end}} }
                panel.datas.selected=2
                panel:onShowMapToggled(true); finish()
                local axe,plank=0,0
                for _,p in ipairs(EtherItemSearch.results or {}) do
                    if p.name=="Base.Axe" then axe=p.count end
                    if p.name=="Base.Plank" then plank=p.count end
                end
                return axe,plank
                """);
        assertArrayEquals(new Object[]{1.0,0.0},result);
    }

    @Test
    void emptyListFallsBackToFilteredTargets() throws Exception {
        Object[] result = runtime().execute("""
                EtherWatchlist.load("")
                square(100,100,0).world={floorObject(100,100,0,item("Base.Axe"))}
                panel.datas.items={ {item={getFullName=function() return "Base.Axe" end}} }
                panel.datas.selected=0
                panel:onShowMapToggled(true); finish()
                return #EtherItemSearch.results,UIMap.drawItems
                """);
        assertArrayEquals(new Object[]{1.0,true},result);
    }

    @Test
    void addingToListRefreshesTargetsWhileDisplayStaysOn() throws Exception {
        Object[] result = runtime().execute("""
                square(100,100,0).world={floorObject(100,100,0,item("Base.Axe")),
                                         floorObject(100,100,0,item("Base.Plank"))}
                UIMap.drawItems=true; UIMap.drawItemEsp=false
                panel:onShowMapToggled(true); finish()
                -- Axe and Plank share one square, so aggregation keeps ONE row there; the proof that
                -- targets were refreshed is the per-position count going 1 -> 2.
                local firstCount=EtherItemSearch.results[1].count
                EtherWatchlist.toggle("Base.Plank")
                panel:onWatchlistChanged(); finish()
                return firstCount,#EtherItemSearch.results,EtherItemSearch.results[1].count,UIMap.drawItems
                """);
        assertArrayEquals(new Object[]{1.0,1.0,2.0,true},result);
    }

    @Test
    void clearingListStopsTargetingOldItemsButKeepsDisplayOn() throws Exception {
        Object[] result = runtime().execute("""
                UIMap.drawItems=true; UIMap.drawItemEsp=false
                panel:onShowMapToggled(true); finish()
                EtherWatchlist.clear()
                panel:onWatchlistChanged(); finish()
                return panel.statusText,UIMap.drawItems
                """);
        assertArrayEquals(new Object[]{"清单为空: 先勾选物品并加入清单",true},result);
    }

    @Test
    void oneDisplayDoesNotForceTheOther() throws Exception {
        Object[] result = runtime().execute("""
                UIMap.drawItems=false; UIMap.drawItemEsp=false
                panel:onShowMapToggled(true)
                local mapON, espOFF = UIMap.drawItems and true or false, UIMap.drawItemEsp and true or false
                panel:onShowMapToggled(false)
                panel:onEspToggled(true)
                return mapON, espOFF, UIMap.drawItems, UIMap.drawItemEsp
                """);
        assertArrayEquals(new Object[]{true,false,false,true},result);
    }

    // ---- 独立显示下的结果/失败/超时提示 (原意图保留, 驱动方式改为勾选显示) ----

    @Test
    void espOnlyCompletionIsReported() throws Exception {
        Object[] result = runtime().execute("""
                UIMap.drawItems=false; UIMap.drawItemEsp=false
                panel:onEspToggled(true); finish()
                return panel.statusText,UIMap.drawItems,UIMap.drawItemEsp,#EtherItemSearch.results
                """);
        assertArrayEquals(new Object[]{"未找到该物品",false,true,0.0},result);
    }

    @Test
    void mapOnlyCompletionIsReported() throws Exception {
        Object[] result = runtime().execute("""
                UIMap.drawItems=false; UIMap.drawItemEsp=false
                panel:onShowMapToggled(true); finish()
                return panel.statusText,UIMap.drawItems,UIMap.drawItemEsp,#EtherItemSearch.results
                """);
        assertArrayEquals(new Object[]{"未找到该物品",true,false,0.0},result);
    }

    @Test
    void hitsSurviveTurningOffTheOtherDisplay() throws Exception {
        Object[] result = runtime().execute("""
                square(100,100,0).world={floorObject(100,100,0,item("Base.Axe"))}
                UIMap.drawItems=false; UIMap.drawItemEsp=false
                panel:onShowMapToggled(true)
                panel:onEspToggled(true)
                finish()
                panel:onEspToggled(false)
                return panel.statusText,UIMap.drawItems,UIMap.drawItemEsp,#EtherItemSearch.results,
                    EtherItemSearch.results[1].count
                """);
        assertArrayEquals(new Object[]{"命中",true,false,1.0,1.0},result);
    }

    @Test
    void disablingTheOnlyDisplayBeforeCompletionStillReportsTheResult() throws Exception {
        Object[] result = runtime().execute("""
                UIMap.drawItems=false; UIMap.drawItemEsp=false; clockStep=1
                panel:onShowMapToggled(true)
                panel:onShowMapToggled(false)
                finish()
                return panel.statusText,UIMap.drawItems,UIMap.drawItemEsp
                """);
        assertArrayEquals(new Object[]{"未找到该物品",false,false},result);
    }

    @Test
    void bothDisplaysOffClearTheCompletedStatus() throws Exception {
        Object[] result = runtime().execute("""
                UIMap.drawItems=false; UIMap.drawItemEsp=false
                panel:onShowMapToggled(true)
                panel:onEspToggled(true)
                finish()
                panel:onShowMapToggled(false)
                panel:onEspToggled(false)
                return panel.statusText==nil,UIMap.drawItems,UIMap.drawItemEsp
                """);
        assertArrayEquals(new Object[]{true,false,false},result);
    }

    @Test
    void espOnlyReportsReadFailureInsteadOfNotFound() throws Exception {
        Object[] actual=runtime().execute("""
                local broken=item("Base.Axe");broken.getFullType=function() error("broken getter") end
                square(100,100,0).world={floorObject(100,100,0,broken)}
                UIMap.drawItems=false;UIMap.drawItemEsp=false
                panel:onEspToggled(true);finish()
                return panel.statusText,EtherItemSearch.progress.state,UIMap.drawItems,UIMap.drawItemEsp
                """);
        assertArrayEquals(new Object[]{"扫描失败，已停止；请重新搜索","error",false,true},actual);
    }

    @Test
    void mapOnlyReportsTimeoutInsteadOfNotFound() throws Exception {
        Object[] actual=runtime().execute("""
                clockStep=1;UIMap.drawItems=false;UIMap.drawItemEsp=false
                panel:onShowMapToggled(true);now=now+120001;finish()
                return panel.statusText,EtherItemSearch.progress.state,UIMap.drawItems,UIMap.drawItemEsp
                """);
        assertArrayEquals(new Object[]{"扫描超时，已停止；请重新搜索","timeout",true,false},actual);
    }

    @Test
    void cachedRunningProgressDoesNotReplaceFinalHitMessage() throws Exception {
        Object[] actual=runtime().execute("""
                local items={};for i=1,300 do items[i]=item("Base.Axe") end
                square(100,100,0).objects={containerObject(100,100,0,items)}
                clockStep=1;UIMap.drawItems=false;UIMap.drawItemEsp=false
                panel:onEspToggled(true);tick()
                if type(panel.updateScanStatus)=="function" then panel:updateScanStatus() end
                local state=EtherItemSearch.progress.state;local live=panel.statusText
                finish();if type(panel.updateScanStatus)=="function" then panel:updateScanStatus() end
                return state,string.find(live," | ",1,true)~=nil,panel.statusText
                """);
        assertArrayEquals(new Object[]{"running",true,"命中"},actual);
    }


    @Test
    void layerModeButtonCyclesAndPersists() throws Exception {
        Object[] result = runtime().execute("""
                local seen = {}
                local saved = {}
                setItemScanLayerMode = function(v) saved[#saved+1] = v end
                local startMode = EtherItemSearch.layerMode
                for i = 1, 4 do
                    panel:cycleLayerMode()
                    seen[i] = EtherItemSearch.layerMode
                end
                return startMode, seen[1], seen[2], seen[3], seen[4], #saved, saved[1], saved[2], saved[3]
                """);
        assertArrayEquals(new Object[]{0.0, 1.0, 2.0, 0.0, 1.0, 4.0, 1.0, 2.0, 0.0}, result);
    }

    @Test
    void layerModeStartsAtPersistedAllFloorsWhenNothingWasSaved() throws Exception {
        Object[] result = runtime().execute("""
                local title = EtherRadarPanel.layerModeTitle()
                return EtherItemSearch.layerMode, title, title ~= nil and #title > 0
                """);
        assertArrayEquals(new Object[]{0.0, "全部楼层", true}, result);
    }
    @Test
    void vehicleRowRendersLikeAFurnitureRowAndLeavesTheListUnclipped() throws Exception {
        LuaTestRuntime lua = vehicleRuntime();
        lua.resource("modcore/lua/components/ui/EtherTheme.lua");
        lua.resource("modcore/lua/components/ui/EtherFastList.lua");
        Object[] result = lua.execute("""
                local list=panel.datas
                list.items={{text="Van",item={key="Base.Van"}}}
                list.height,list.width,list.itemheight,list.font=28,400,28,UIFont.Small
                list.backgroundColor,list.columns={a=0,r=0,g=0,b=0},{}
                list.doDrawItem=EtherRadarPanel.drawDatas
                list.getMouseY=function() return 0 end
                list.isVScrollBarVisible=function() return false end
                list.parentsHaveScrollChildren=function() return false end
                list.drawRect=function() end
                list.setScrollHeight=function() end
                list.updateSmoothScrolling=function() end
                list.updateTooltip=function() end
                function list:setStencilRect() self.clipped=true end
                function list:clearStencilRect() self.clipped=false end
                drawn={}
                function list:drawText(text) table.insert(drawn,text) end
                function resolveTexture() return nil end
                EtherTheme.drawRowUnderlay=function() end
                EtherFastList.prerender(list)
                return drawn[1],drawn[2],list.clipped,list.items[1].height
                """);
        assertArrayEquals(new Object[]{"Van  [Base.Van]",null,false,28.0}, result);
    }

    @Test
    void catalogKeepsUnloadedModelsAndSelectionWhileVehiclesComeAndGo() throws Exception {
        Object[] result = vehicleRuntime().execute("""
                panel:setTrackingMode("vehicles"); tick(); panel:updateVehicleCatalog()
                local first=panel.datas.items
                local initialCount=#first
                panel.datas.selected=2; panel:selectVehicle("Base.Van")
                panel.datas.checked["Base.Van"]=true; panel.datas:setYScroll(-24)
                loaded=false; now=now+1100; tick(); panel:updateVehicleCatalog()
                return initialCount, #panel.datas.items, first==panel.datas.items, catalogReads,
                    panel.datas.selected, panel.datas:getYScroll(), panel.datas.checked["Base.Van"]
                """);
        assertArrayEquals(new Object[]{2.0,2.0,true,1.0,2.0,-24.0,true}, result);
    }

    @Test
    void searchingVariantIdAndClickingRowCanTrackAnUnloadedModel() throws Exception {
        Object[] result = vehicleRuntime().execute("""
                loaded=false; panel:setTrackingMode("vehicles"); tick(); panel:updateVehicleCatalog()
                panel.searchId:setText("vanservice"); panel:applyFilter()
                local rows=#panel.datas.items
                EtherRadarPanel.onListMouseDown(panel,panel.datas,40,0)
                local targets,count=panel:trackingTargets()
                panel:onShowMapToggled(true); tick()
                local noMarker=#(EtherItemSearch.results or {})==0
                loaded=true; now=now+150; tick()
                local hit=EtherItemSearch.results and EtherItemSearch.results[1]
                panel:setTrackingMode("items")
                return rows,count,targets["Base.Van"],noMarker,hit and hit.x,EtherItemSearch.results==nil
                """);
        assertArrayEquals(new Object[]{1.0,1.0,true,true,105.25,true}, result);
    }

    @Test
    void closingThePanelStopsTheCatalogButKeepsVehicleMarkers() throws Exception {
        Object[] result = vehicleRuntime().execute("""
                loaded=true; panel:setTrackingMode("vehicles"); tick(); panel:updateVehicleCatalog()
                panel.datas.rowAt=function() return 2 end
                EtherRadarPanel.onListMouseDown(panel,panel.datas,5,0)
                panel:addCheckedToWatchlist()
                panel:onShowMapToggled(true); panel:onEspToggled(true); tick()
                panel:cycleLayerMode(); tick()
                local afterFloor=requestedFloor
                panel.visible=false; now=now+1100; tick()
                local hitsWhileHidden=#(EtherItemSearch.results or {})
                panel:onShowMapToggled(false); tick()
                local stillShowing=EtherItemSearch.isWorldEnabled() and #(EtherItemSearch.results or {})==1
                panel:onEspToggled(false)
                return savedVehicles,afterFloor,hitsWhileHidden,stillShowing,EtherItemSearch.results==nil
                """);
        assertArrayEquals(new Object[]{"Base.Van",1.0,1.0,true,true}, result);
    }

    private static LuaTestRuntime vehicleRuntime() throws Exception {
        LuaTestRuntime lua=runtime();
        lua.execute("""
                function tr(key) return key end
                ISScrollingListBox=ISPanel
                function ISScrollingListBox.onMouseDown(list,x,y) list.selected=list:rowAt(x,y) end
                UIMap.drawItems=false; UIMap.drawItemEsp=false
                local function entry()
                    return {text="",getInternalText=function(self)return self.text end,
                        setText=function(self,text)self.text=text end}
                end
                panel.searchName=entry(); panel.searchId=entry(); panel.itemList={}
                function panel.datas:clear() self.items={}; self.selected=0 end
                function panel.datas:addItem(text,item) table.insert(self.items,{text=text,item=item}) end
                function panel.datas:getYScroll() return self.scroll or 0 end
                function panel.datas:setYScroll(y) self.scroll=y end
                function panel.datas:rowAt() return 1 end
                panel.datas.checked={}
                function getVehicleWatchlist() return savedVehicles or "" end
                function setVehicleWatchlist(value) savedVehicles=value end
                function getVehicleScanLayerMode() return floorMode or 0 end
                function setVehicleScanLayerMode(value) floorMode=value end
                catalogReads=0; loaded=true
                function vehicleTrackCollect(frame, targets, layer, withCatalog)
                    requestedFloor=layer
                    if withCatalog then
                        catalogReads=catalogReads+1
                        frame.rows={
                            {key="Garage.Truck",name="Truck",lname="truck",lfid="garage.truck"},
                            {key="Base.Van",name="Van",lname="van",lfid="base.van;base.vanservice"}}
                    end
                    frame.hits={}
                    if loaded and targets and targets["Base.Van"] then
                        frame.hits={{key="Base.Van",name="Van",x=105.25,y=100,z=0}}
                    end
                end
                """);
        return lua;
    }

    static LuaTestRuntime runtime() throws Exception {
        LuaTestRuntime lua=ItemSearchTestRuntime.create();
        var translations=(se.krka.kahlua.vm.KahluaTable)lua.environment.rawget("translations");
        // Native translations enter Lua as Java strings, not Lua source literals.
        translations.rawset("UI_ItemSearch_NoResults","未找到该物品");
        translations.rawset("UI_ItemSearch_Searching","搜索中…");
        translations.rawset("UI_RadarPanel_StatusHits","命中");
        translations.rawset("UI_RadarPanel_SelectFirst","请先搜索或选择物品");
        translations.rawset("UI_RadarPanel_WatchEmpty","清单为空: 先勾选物品并加入清单");
        translations.rawset("UI_RadarPanel_ScanError","扫描失败，已停止；请重新搜索");
        translations.rawset("UI_RadarPanel_ScanTimeout","扫描超时，已停止；请重新搜索");
        translations.rawset("UI_RadarPanel_ScanProgress","扫描 {phase} | 格 {cells} / 物品 {items} | {seconds}s");
        translations.rawset("UI_RadarPanel_LayerAll","全部楼层");
        translations.rawset("UI_RadarPanel_LayerPM2","本层±2");
        translations.rawset("UI_RadarPanel_LayerCurrent","仅本层");
        lua.resource("modcore/lua/components/ui/EtherWatchlist.lua");
        lua.resource("modcore/lua/components/panels/EtherRadarPanel.lua");
        lua.execute("""
                EtherWatchlist.load("Base.Axe")
                panel=setmetatable({datas={selected=0,items={}}},EtherRadarPanel)
                """);
        return lua;
    }
}
