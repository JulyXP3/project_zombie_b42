package modcore;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class FurnitureTrackingLuaTest {
    @Test void furnitureWillNotTrackAnUnselectedFilteredList() throws Exception {
        Object[] got = runtime().execute("""
                if type(panel.setTrackingMode) ~= "function" then return "missing mode tabs" end
                panel:setTrackingMode("furniture"); panel:updateFurnitureCatalog()
                panel:onShowMapToggled(true); finish()
                local skipped = EtherItemSearch.results == nil and not EtherItemSearch.isMinimapEnabled()
                panel:selectFurniture("office_1")
                panel:onShowMapToggled(true); finish()
                return skipped, #EtherItemSearch.results, EtherItemSearch.results[1].name
                """);
        assertArrayEquals(new Object[]{true,1.0,"Cubicle"},got);
    }

    @Test void switchingMidScanDoesNotPublishOldTargetsOrChangeTheOtherMapsFlag() throws Exception {
        Object[] got = runtime().execute("""
                if type(panel.setTrackingMode) ~= "function" then return "missing mode tabs" end
                panel:onShowMapToggled(true); local pending=EtherItemSearch._cursor.ticket
                panel:setTrackingMode("furniture"); panel:updateFurnitureCatalog()
                local oldGone = EtherItemSearch.results == nil and not EtherItemSearch.isMinimapEnabled()
                local paused = itemScanStep(pending, 3).state
                panel:selectFurniture("office_1"); panel:onEspToggled(true); finish()
                local name = EtherItemSearch.results[1].name
                local itemMapStillOn = UIMap.drawItems
                panel:setTrackingMode("items"); finish()
                return oldGone, paused, name, itemMapStillOn, EtherItemSearch.results[1].name,
                    EtherItemSearch.isMinimapEnabled(), EtherItemSearch.isWorldEnabled()
                """);
        assertArrayEquals(new Object[]{true,"cancelled","Cubicle",true,"Base.Axe",true,false},got);
    }

    @Test void furnitureConfigAndSelectionDoNotDependOnTheCurrentFilter() throws Exception {
        Object[] got = runtime().execute("""
                if type(panel.setTrackingMode) ~= "function" then return "missing mode tabs" end
                function getFurnitureWatchlist() return "unknown_1" end
                panel:setTrackingMode("furniture"); panel:updateFurnitureCatalog()
                local initialFloor = EtherItemSearch.getLayerMode()
                panel:selectFurniture("office_1")
                panel.searchName:setText("absent"); panel:applyFilter()
                panel:onShowMapToggled(true); finish()
                local name = EtherItemSearch.results[1].name
                panel.datas.checked["office_4"]=true; panel:addCheckedToWatchlist(); finish()
                panel:cycleLayerMode(); finish()
                panel:setTrackingMode("items")
                return name, savedFurniture, EtherWatchlist.encode(), initialFloor,
                    savedFurnitureFloor, EtherItemSearch.getLayerMode()
                """);
        assertArrayEquals(new Object[]{"Cubicle","unknown_1;office_4","Base.Axe",2.0,0.0,0.0},got);
    }

    @Test void disablingTheLastFurnitureDisplayCancelsAndMultiplayerKeepsItUsable() throws Exception {
        Object[] got = runtime().execute("""
                if type(panel.setTrackingMode) ~= "function" then return "missing mode tabs" end
                panel:setTrackingMode("furniture"); panel:updateFurnitureCatalog()
                panel:selectFurniture("office_1"); panel:onShowMapToggled(true)
                local pending=EtherItemSearch._cursor.ticket
                panel:onShowMapToggled(false)
                local paused=itemScanStep(pending,3).state
                panel:onShowMapToggled(true); finish()
                -- 联机不再使家具模式失效: 切走后仍能切回并继续追踪
                multiplayer=true
                local stillOn=EtherItemSearch.isMinimapEnabled()
                local switchedBack=panel:setTrackingMode("furniture")
                tick()
                return paused, stillOn, switchedBack, EtherItemSearch.mode, UIMap.drawItems
                """);
        assertArrayEquals(new Object[]{"cancelled",true,true,"furniture",false},got);
    }

    @Test void rebuiltPanelKeepsTheSelectedTargetAndItsSearchText() throws Exception {
        Object[] got = runtime().execute("""
                panel:setTrackingMode("furniture"); panel:updateFurnitureCatalog()
                panel.searchName:setText("cubicle");panel:applyFilter()
                panel:selectFurniture("office_1"); panel:onShowMapToggled(true); finish()
                local replacement = setmetatable({datas=panel.datas,searchName=panel.searchName,searchId=panel.searchId,itemList={}},EtherRadarPanel)
                replacement:restoreModeView("furniture"); replacement:updateFurnitureCatalog(); finish()
                local results=EtherItemSearch.results or {}
                return replacement.furnitureSelection, replacement.searchName:getInternalText(), #results, results[1] and results[1].name
                """);
        assertArrayEquals(new Object[]{"office_1","cubicle",1.0,"Cubicle"},got);
    }

    @Test void newWorldHidesFurnitureResultsEvenBeforeTheNextUpdate() throws Exception {
        Object[] got = runtime().execute("""
                panel:setTrackingMode("furniture"); panel:updateFurnitureCatalog()
                panel:selectFurniture("office_1"); panel:onShowMapToggled(true); panel:onEspToggled(true); finish()
                cell={}
                return EtherItemSearch.isMinimapEnabled(), EtherItemSearch.isWorldEnabled()
                """);
        assertArrayEquals(new Object[]{false,false},got);
    }

    @Test void trackingSearchIsFirstAndModeButtonsAreBelowTheResults() throws Exception {
        Object[] got = runtime().execute("""
                translations.UI_Tracking_Items="Items";translations.UI_Tracking_Furniture="Furniture"
                translations.UI_Nav_Radar="Tracking"
                UICheckbox={new=function(self,x,y,title,enabled,callback) return UIButton:new(x,y,24,24,title,callback) end}
                local makeEntry=ISTextEntryBox.new
                ISTextEntryBox.new=function(...)
                    local field=makeEntry(...); function field:setText(value) self.text=value end; return field
                end
                local makeList=EtherFastList.new
                EtherFastList.new=function(...)
                    local list=makeList(...); function list:setYScroll(y) self.offset=y end
                    function list:getYScroll() return self.offset end; return list
                end
                panel=EtherRadarPanel:new(0,0,260,400); panel:createChildren()
                local itemTab, furnitureTab=buttons[1], buttons[2]
                local before=EtherItemSearch.mode
                furnitureTab.callback(); panel:updateFurnitureCatalog()
                local hasTitle=false
                for _, label in ipairs(panel.texts) do if label.text == "Tracking" then hasTitle=true end end
                local searchBottom=math.max(panel.searchName.y+panel.searchName.height, panel.searchId.y+panel.searchId.height)
                return hasTitle, searchBottom<=panel.datas.y, panel.datas.y+panel.datas.height<=itemTab.y,
                    itemTab.y==furnitureTab.y, itemTab.x+itemTab.width<=furnitureTab.x,
                    furnitureTab.y+furnitureTab.height<=panel.addBtn.y, furnitureTab.x+furnitureTab.width<=panel.width,
                    before, EtherItemSearch.mode
                """);
        assertArrayEquals(new Object[]{false,true,true,true,true,true,true,"items","furniture"},got);
    }

    @Test void singlePlayerItemsKeepSearchAboveTheListAndResultCountBelowTheButtons() throws Exception {
        var lua = runtime();
        lua.resource("modcore/lua/components/ui/UIItemTables.lua");
        Object[] got = lua.execute("""
                translations.UI_ItemCreator_Title_FilterByName="Name"
                translations.UI_ItemCreator_Title_FilterById="ID"
                local ordered, inBounds = true,true
                for _, width in ipairs({260,720}) do
                    local page=UIItemTables:new(0,0,width,400); page:createChildren()
                    local name, id=page.filterByName,page.filterById
                    local list, first=page.datas,page.buttonList[1]
                    local searchBottom=math.max(name.y+name.height, id.y+id.height)
                    ordered=ordered and searchBottom<=list.y and list.y+list.height<=first.y
                    for _, btn in ipairs(page.buttonList) do
                        ordered=ordered and btn.y+btn.height<=page.totalTextY
                        inBounds=inBounds and btn.x+btn.width<=page.width
                    end
                    inBounds=inBounds and name.x+name.width<=page.width and id.x+id.width<=page.width
                        and page.totalTextY+EtherTheme.fontHgtSmall<=page.height
                end
                return ordered,inBounds
                """);
        assertArrayEquals(new Object[]{true,true},got);
    }

    @Test void aTallHelpParagraphDoesNotConsumeTheResultsListOrPushStatusOutOfThePanel() throws Exception {
        Object[] got = largeLayoutRuntime().execute("""
                local r=EtherRadarPanel:new(0,0,458,450); r:createChildren()
                local footer=r.groups[#r.groups]
                return (r.datas.height-2)>=3*r.datas.itemheight, footer.y+footer.h<=r.height,
                    r.statusY+38<=r.height
                """);
        assertArrayEquals(new Object[]{true,true,true},got);
    }

    @Test void theFooterShortensStatusButScrollableHelpKeepsTheFullText() throws Exception {
        Object[] got = largeLayoutRuntime().execute("""
                local r=EtherRadarPanel:new(0,0,458,450);r:createChildren()
                r.statusText=repeatText("abcdefghijklmnopqrstuvwxyz ",7); r:render()
                local short=r.lastLine
                local opened, wraps, back=false,false,false
                for _, b in ipairs(buttons) do
                    if b.title=="Help" then
                        r.datas.selected=3; r.datas:setYScroll(-20)
                        b.callback()
                        opened=r.helpView~=nil and r.helpView.visible and r.datas.visible==false
                        if opened then
                            local all={}
                            for _, row in ipairs(r.helpView.items) do all[#all+1]=row.text end
                            local joined=table.concat(all," ")
                            wraps=string.find(joined,"abcdefghijklmnopqrstuvwxyz abcdefghijklmnopqrstuvwxyz",1,true)~=nil
                                and #r.helpView.items*r.helpView.itemheight>r.helpView.height
                        end
                        b.callback()
                        back=r.datas.visible and r.datas.selected==3 and r.datas:getYScroll()==-20
                        break
                    end
                end
                return #short*10<=r.statusW, string.sub(short,-3)=="...", opened, wraps, back
                """);
        assertArrayEquals(new Object[]{true,true,true,true,true},got);
    }

    @Test void bothOutOfGameNoticesWrapInsteadOfDrawingPastTheEdges() throws Exception {
        var lua = largeLayoutRuntime();
        lua.resource("modcore/lua/components/panels/EtherItemCreator.lua");
        Object[] got = lua.execute("""
                player=nil
                local r=EtherRadarPanel:new(0,0,458,450);r:render()
                local s=EtherItemCreator:new(0,0,458,450);s:render()
                local function inside(p)
                    if #p.centredLines<=1 then return false end
                    local first=p.centredLines[1]
                    local last=p.centredLines[#p.centredLines]
                    if first.y<0 or last.y+38>p.height then return false end
                    for _, row in ipairs(p.centredLines) do
                        local half=#row.text*5
                        if row.x-half<0 or row.x+half>p.width then return false end
                    end
                    return true
                end
                return inside(r),inside(s)
                """);
        assertArrayEquals(new Object[]{true,true},got);
    }

    @Test void aShortLabelIsScaledToTheHeightOfACompactButton() throws Exception {
        var lua = largeLayoutRuntime();
        lua.resource("modcore/lua/components/ui/UIButton.lua");
        Object[] got = lua.execute("""
                local b=UIButton:new(0,0,120,24,"Items",function()end,120)
                b.fitTextHeight=true; b:render()
                return fitted~=nil and fitted.scale<1 and fitted.y>=0 and fitted.y+38*fitted.scale<=24
                """);
        assertArrayEquals(new Object[]{true},got);
    }

    private static LuaTestRuntime largeLayoutRuntime() throws Exception {
        LuaTestRuntime lua = runtime();
        lua.execute("""
                function getTextManager()
                    return { getFontHeight=function()return 38 end, MeasureStringX=function(_,_,s)return #s*10 end,
                        DrawString=function(_,_,x,y,scale,t) fitted={x=x,y=y,scale=scale,text=t} end }
                end
                function ISPanel:render() end
                function ISPanel:getWidth() return self.width end
                function ISPanel:getHeight() return self.height end
                function ISPanel:getAbsoluteX() return self.x end
                function ISPanel:getAbsoluteY() return self.y end
                function ISPanel:clearStencilRect() end
                function ISPanel:setStencilRect() end
                function ISPanel:drawText(t) self.lastLine=t end
                function ISPanel:drawTextCentre(t,x,y)
                    self.centredLines=self.centredLines or {};table.insert(self.centredLines,{text=t,x=x,y=y})
                end
                UICheckbox={new=function(self,x,y,title,checked,callback)
                    local b=UIButton:new(x,y,24,24,title,callback)
                    function b:setCheked() end; return b
                end}
                local makeEntry=ISTextEntryBox.new
                ISTextEntryBox.new=function(...)
                    local field=makeEntry(...);function field:setText(value)self.text=value end;return field
                end
                local makeList=EtherFastList.new
                EtherFastList.new=function(...)
                    local list=makeList(...);function list:setYScroll(y)self.offset=y end
                    function list:getYScroll()return self.offset or 0 end;return list
                end
                function repeatText(t,n)
                    local parts={};for i=1,n do parts[i]=t end;return table.concat(parts)
                end
                translations.UI_Tracking_Help="Help"
                translations.UI_RadarPanel_SearchName="Name";translations.UI_RadarPanel_SearchId="ID"
                translations.UI_RadarPanel_Hint=repeatText("The tracking list and markers have separate controls. ",15)
                translations.UI_Tracking_Hint=repeatText("Select furniture before enabling markers. ",8)
                translations.UI_RadarPanel_WorkInGame=repeatText("available only in game ",5)
                translations.UI_ItemCreator_PanelWorkOnlyInGame=repeatText("available only in game ",5)
                """);
        lua.resource("modcore/lua/components/ui/EtherTheme.lua");
        lua.execute("""
                EtherTheme.styleEntry=function()end;EtherTheme.styleList=function()end
                EtherTheme.drawButton=function()return 1,1,1,1 end
                """);
        lua.resource("modcore/lua/components/panels/EtherRadarPanel.lua");
        return lua;
    }

    private static LuaTestRuntime runtime() throws Exception {
        LuaTestRuntime lua = RadarPanelStatusTest.runtime();
        lua.execute("""
                UIMap.drawItems=false; UIMap.drawItemEsp=false
                local a={full="office_1",name="Cubicle",lname="cubicle",lfid="office_1;office_2"}
                local b={full="office_4",name="Cubicle Corner",lname="cubicle corner",lfid="office_4"}
                furnitureMetadata={office_1=a,office_2=a,office_4=b}
                local catalog={state="ready",rows={a,b},bySprite=furnitureMetadata}
                function furnitureCatalogStep() return catalog end
                local function entry()
                    local e={text=""}; function e:getInternalText() return self.text end
                    function e:setText(text) self.text=text end; return e
                end
                panel.searchName=entry(); panel.searchId=entry()
                panel.fullList={}; panel.itemList=panel.fullList
                function panel.datas:clear() self.items={}; self.selected=0 end
                function panel.datas:addItem(name,row) table.insert(self.items,{text=name,item=row}) end
                function panel.datas:getYScroll() return self.yScroll or 0 end
                function panel.datas:setYScroll(y) self.yScroll=y end
                panel.datas.checked={}
                function getFurnitureWatchlist() return "" end
                function setFurnitureWatchlist(value) savedFurniture=value end
                function setFurnitureScanLayerMode(value) savedFurnitureFloor=value end
                local function placed(id) return {sprite=id,getContainerCount=function() return 0 end} end
                square(100,100,0).objects={placed("office_2"), placed("office_4")}
                square(101,100,0).world={floorObject(101,100,0,item("Base.Axe"))}
                """);
        return lua;
    }
}
