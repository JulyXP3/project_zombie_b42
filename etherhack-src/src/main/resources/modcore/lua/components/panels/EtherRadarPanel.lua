require "ISUI/ISPanel"

EtherRadarPanel = ISPanel:derive("EtherRadarPanel");

local fontHeightSmall = getTextManager():getFontHeight(UIFont.Small)
local modes = {"items", "furniture", "vehicles"}
local modeTitles = {items="UI_Tracking_Items", furniture="UI_Tracking_Furniture", vehicles="UI_Tracking_Vehicles"}
local layerTitles = {"UI_RadarPanel_LayerAll", "UI_RadarPanel_LayerPM2", "UI_RadarPanel_LayerCurrent"}
local scanPhases = {
    coverage="UI_RadarPanel_PhaseCoverage", copy="UI_RadarPanel_PhaseCopy", prune="UI_RadarPanel_PhasePrune",
    squares="UI_RadarPanel_PhaseSquares", vehicles="UI_RadarPanel_PhaseVehicles", delta="UI_RadarPanel_PhaseDelta",
    export="UI_RadarPanel_PhaseExport", done="UI_RadarPanel_PhaseDone",
};
local CHECK_TEX = {};
local CHECK_W, CHECK_HIT_W = 16, 22;

local function fullId(item)
    if item == nil then return nil end
    if type(item) == "table" and item.full ~= nil then return item.full end
    if type(item) == "table" and item.key ~= nil then return item.key end
    return item:getFullName();
end

local function checkTexture(on)
    local key = on and "on" or "off";
    if CHECK_TEX[key] == nil then
        CHECK_TEX[key] = resolveTexture(on
            and "modcore/media/ui/checkbox_checked.png"
            or "modcore/media/ui/checkbox_unchecked.png") or false;
    end
    return CHECK_TEX[key];
end

function EtherRadarPanel:_group(x, y, w, h)
    table.insert(self.groups, {x=x, y=y, w=w, h=h});
end

function EtherRadarPanel:_text(x, y, text)
    table.insert(self.texts, {x=x, y=y, text=text});
end

local function fitStatus(text, width)
    text = string.gsub(text, "[\r\n]+", " ");
    local tm = getTextManager();
    if tm:MeasureStringX(UIFont.Small, text) <= width then return text end
    local chars = EtherTheme.utf8Chars(text);
    local lo, hi = 0, #chars;
    while lo < hi do
        local mid = math.floor((lo + hi + 1) / 2);
        local candidate = table.concat(chars, "", 1, mid) .. "...";
        if tm:MeasureStringX(UIFont.Small, candidate) <= width then lo = mid;
        else hi = mid - 1; end
    end
    return table.concat(chars, "", 1, lo) .. "...";
end

function EtherRadarPanel:refreshHelp(status)
    if not self.helpOpen or (self.helpMode == self.mode and self.helpStatus == status) then return end
    local list = self.helpView;
    local scroll = self.helpMode == self.mode and list:getYScroll() or 0;
    self.helpMode, self.helpStatus = self.mode, status;
    local key = self.mode == "furniture" and "UI_Tracking_Hint" or self.mode == "vehicles" and "UI_Tracking_VehicleHint" or "UI_RadarPanel_Hint";
    local text = tr(key);
    if status ~= nil and status ~= "" then text = text .. "\n\n" .. status; end
    list:clear();
    for _, line in ipairs(EtherTheme.wrapHint(text, list.width - 36)) do list:addItem(line, line); end
    list:setYScroll(math.max(scroll, math.min(0, list.height - #list.items * list.itemheight)));
end

function EtherRadarPanel:toggleHelp()
    self.helpOpen = not self.helpOpen;
    if self.helpOpen and self.helpView == nil then
        local results = self.datas;
        local list = EtherFastList:new(results.x, results.y, results.width, results.height);
        list:initialise();list:instantiate();
        list.itemheight = EtherTheme.fontHgtHint + 4;
        list.doDrawItem = function(view, y, row)
            EtherTheme.drawHintText(view, row.text, 10, y + 2, EtherTheme.text);
            return y + view.itemheight;
        end;
        EtherTheme.styleList(list);
        self:addChild(list);
        self.helpView = list;
    end
    self.datas:setVisible(not self.helpOpen);
    self.helpView:setVisible(self.helpOpen);
    self.helpBtn.title = getTranslate(self.helpOpen and "UI_Tracking_BackToResults" or "UI_Tracking_Help");
    self:refreshHelp(self.statusSource);
end

function EtherRadarPanel:prerender()
    self:setStencilRect(0, 2, self:getWidth(), self:getHeight() - 4);
    ISPanel.prerender(self);
    if self.localPlayer == nil or self.groups == nil then return end
    for _, g in ipairs(self.groups) do EtherTheme.drawTileBox(self, g.x, g.y, g.w, g.h, false, 8); end
    local color = EtherTheme.text;
    for _, t in ipairs(self.texts) do
        self:drawText(t.text, t.x, t.y, color.r, color.g, color.b, color.a or 1, UIFont.Small);
    end
end

function EtherRadarPanel:render()
    ISPanel.render(self);
    self:clearStencilRect();
    if self.localPlayer == nil then
        EtherTheme.drawCenteredNotice(self, self.workInGameText);
        return
    end
    if self.mode ~= EtherItemSearch.mode or self.viewSession ~= EtherItemSearch.views then
        self:restoreModeView(EtherItemSearch.mode);
    end
    self:updateFurnitureCatalog();
    self:updateVehicleCatalog();
    local view = EtherItemSearch.views[self.mode];
    if view ~= nil then view.scroll = self.datas:getYScroll(); end
    self.showCb:setCheked(EtherItemSearch.isMinimapEnabled());
    self.espCb:setCheked(EtherItemSearch.isWorldEnabled());
    self:updateScanStatus();
    local status = self.statusText;
    if status == nil and self.mode == "vehicles" then status = self:vehicleStatus(); end
    if status ~= nil and self.mode == "furniture" and self:trackingActive() then
        local watch = self:watchlist();
        local _, count = self:furnitureWatchTargets();
        local selected = self.furnitureCatalog and self.furnitureCatalog.bySprite[self.furnitureSelection];
        if watch.count() > 0 and count > 0 then
            status = tr("UI_Tracking_UsingList") .. " · " .. status;
        elseif selected ~= nil then
            status = selected.name .. " · " .. status;
        end
    end
    if status ~= self.statusSource then
        self.statusSource = status;
        self.statusLine = status and fitStatus(status, self.statusW);
    end
    if self.statusLine ~= nil then
        local td = EtherTheme.textDim;
        self:setStencilRect(self.statusX, self.statusY, self.statusW, fontHeightSmall + 2);
        self:drawText(self.statusLine, self.statusX, self.statusY, td.r, td.g, td.b, 1, UIFont.Small);
        self:clearStencilRect();
    end
    self:refreshHelp(status);
end

function EtherRadarPanel:initList()
    local items = getAllItems();
    local list = {};
    for i = 0, items:size() - 1 do
        local item = items:get(i);
        if not item:getObsolete() and not item:isHidden() then
            local name, full = item:getDisplayName(), item:getFullName() or "";
            list[#list + 1] = {item=item, name=name, full=full, lname=string.lower(name),
                lfid=string.lower(full), lid=string.lower(item:getName() or "")};
        end
    end
    table.sort(list, function(a, b)
        if a.lname == b.lname then return a.full < b.full end
        return not string.sort(a.lname, b.lname);
    end);
    self.itemList, self.fullList = list, list;
    self:applyFilter();
end

function EtherRadarPanel:applyFilter(selected)
    if self.restoringQuery then return end
    local name = string.lower(self.searchName:getInternalText() or "");
    local id = string.lower(self.searchId:getInternalText() or "");
    if self.mode == "furniture" then selected = self.furnitureSelection; end
    if self.mode == "vehicles" then selected = self.vehicleSelection; end
    local vehicles = self.mode == "vehicles";
    self.datas:clear();
    self.totalResult = 0;
    for _, row in ipairs(self.fullList or {}) do
        local okName = name == "" or string.find(row.lname, name, 1, true);
        local okId = id == "" or string.find(row.lfid, id, 1, true) or (row.lid and string.find(row.lid, id, 1, true));
        if okName and okId then
            self.datas:addItem(row.name, row.item or row);
            self.totalResult = self.totalResult + 1;
            if selected ~= nil and (vehicles and row.key or row.full) == selected then self.datas.selected = self.totalResult; end
        end
    end
end

function EtherRadarPanel:watchlist()
    if self.mode == "vehicles" then
        if self.vehicleWatchlist == nil then
            self.vehicleWatchlist = EtherWatchlist.new();
            self.vehicleWatchlist.load(getVehicleWatchlist());
        end
        return self.vehicleWatchlist;
    end
    if self.mode ~= "furniture" then return EtherWatchlist end
    if self.furnitureWatchlist == nil then
        self.furnitureWatchlist = EtherWatchlist.new();
        self.furnitureWatchlist.load(getFurnitureWatchlist());
    end
    return self.furnitureWatchlist;
end

function EtherRadarPanel:furnitureWatchTargets()
    local targets, count = {}, 0;
    if self.furnitureCatalog ~= nil then
        local watch = self:watchlist();
        for i = 1, watch.count() do
            local row = self.furnitureCatalog.bySprite[watch.at(i)];
            if row ~= nil and not targets[row.full] then
                targets[row.full], count = true, count + 1;
            end
        end
    end
    return targets,count;
end

function EtherRadarPanel:vehicleTargets()
    local watch = self:watchlist();
    if watch.count() > 0 then return watch.targets(), watch.count(); end
    -- 临时勾选优先于当前选中行; 过滤后看不见的勾选仍有效 (与物品模式清单口径一致)
    local targets, count = {}, 0;
    for key in pairs(self.datas.checked or {}) do targets[key], count = true, count + 1; end
    if count > 0 then return targets, count; end
    local selected = self.vehicleSelection;
    if selected ~= nil then return {[selected]=true}, 1; end
    return nil, 0;
end

function EtherRadarPanel:trackingTargets()
    if self.mode == "furniture" then
        local targets,count = self:furnitureWatchTargets();
        if count > 0 then return targets,count end
        local selected = self.furnitureCatalog and self.furnitureCatalog.bySprite[self.furnitureSelection];
        if selected ~= nil then return {[selected.full]=true}, 1 end
        return nil,0;
    end
    if self.mode == "vehicles" then return self:vehicleTargets(); end
    if EtherWatchlist.count() > 0 then return EtherWatchlist.targets(), EtherWatchlist.count() end
    local data = self.datas or {};
    local items = data.items or {};
    local selected = items[data.selected or 0];
    if selected ~= nil and selected.item ~= nil then return {[fullId(selected.item)]=true}, 1 end
    local targets, count = {}, 0;
    for _, row in ipairs(items) do
        local id = fullId(row.item);
        if id ~= nil then targets[id], count = true, count + 1; end
    end
    if count == 0 then return nil, 0 end
    return targets, count;
end

function EtherRadarPanel:saveModeView()
    local mode = self.mode or "items";
    local id;
    if mode == "furniture" then id = self.furnitureSelection;
    elseif mode == "vehicles" then id = self.vehicleSelection;
    else
        local selected = self.datas.items[self.datas.selected or 0];
        id = selected and fullId(selected.item);
    end
    EtherItemSearch.views[mode] = {name=self.searchName:getInternalText(), id=self.searchId:getInternalText(),
        selected=id, checked=self.datas.checked, scroll=self.datas:getYScroll()};
end

function EtherRadarPanel:restoreModeView(mode)
    if self.viewSession ~= EtherItemSearch.views then
        self.viewSession = EtherItemSearch.views;
        self.furnitureWatchlist,self.furnitureCatalog,self.vehicleWatchlist = nil,nil,nil;
        if EtherWatchlistPopup ~= nil and EtherWatchlistPopup.instance ~= nil then EtherWatchlistPopup.instance:close(); end
    end
    self.mode = mode;
    self._scanHandle, self.statusText = nil,nil;
    self.catalogStopped = nil;
    local view = EtherItemSearch.views[mode] or {};
    self.restoringQuery = true;
    self.searchName:setText(view.name or "");
    self.searchId:setText(view.id or "");
    self.restoringQuery = false;
    self.datas.checked = view.checked or {};
    if mode == "furniture" then
        self.furnitureSelection = view.selected;
        self.fullList = self.furnitureCatalog and self.furnitureCatalog.rows or {};
        if self.furnitureCatalog == nil then self.statusText = tr("UI_Tracking_CatalogLoading"); end
    elseif mode == "vehicles" then
        self.vehicleSelection = view.selected;
        EtherItemSearch.setVehicleCatalogPanel(self);
        if EtherItemSearch.vehicleRows == nil and EtherItemSearch.vehicleAvailable() then
            EtherItemSearch.vehicleTick(getPlayer());
        end
        self.fullList = EtherItemSearch.vehicleRows or {};
    else
        self.fullList = self.itemList or {};
    end
    self:applyFilter(view.selected);
    self.datas:setYScroll(view.scroll or 0);
    self:refreshLayerLabel();
    self:refreshWatchLabel();
end

function EtherRadarPanel:setTrackingMode(mode)
    if mode == (self.mode or "items") and mode == EtherItemSearch.mode then return true end
    if mode == "furniture" and not EtherItemSearch.furnitureAvailable() then
        self.statusText = tr("UI_Tracking_FurnitureUnavailable");
        return false;
    end
    if mode == "vehicles" and not EtherItemSearch.vehicleAvailable() then return false; end
    self:saveModeView();
    if not EtherItemSearch.setMode(mode) then return false end
    if EtherWatchlistPopup ~= nil and EtherWatchlistPopup.instance ~= nil then EtherWatchlistPopup.instance:close(); end
    self:restoreModeView(mode);
    if mode == "vehicles" then
        EtherItemSearch.setVehicleTargets((self:trackingTargets()));
    end
    return true;
end

function EtherRadarPanel:updateVehicleCatalog()
    local rows = EtherItemSearch.vehicleRows;
    if self.mode ~= "vehicles" or rows == nil or rows == self.fullList then return; end
    self.fullList = rows;
    self:applyFilter();
end

function EtherRadarPanel:updateFurnitureCatalog()
    if self.mode ~= "furniture" or self.furnitureCatalog ~= nil or self.catalogStopped then return end
    if not EtherItemSearch.furnitureAvailable() then return end
    local ok, frame = pcall(furnitureCatalogStep);
    if not ok or frame == nil or frame.state == "error" or frame.state == "timeout" then
        self.catalogStopped = true;
        self.statusText = tr("UI_Tracking_CatalogError");
    elseif frame.state == "ready" then
        self.furnitureCatalog, self.fullList = frame,frame.rows;
        self:applyFilter();
        local view = EtherItemSearch.views.furniture;
        if view ~= nil then self.datas:setYScroll(view.scroll or 0); end
        self.statusText = #frame.rows == 0 and tr("UI_Tracking_CatalogEmpty") or nil;
        EtherItemSearch.updateFurnitureTargets((self:trackingTargets()));
    end
end

function EtherRadarPanel:selectFurniture(id)
    if self.mode ~= "furniture" then return end
    self.furnitureSelection = id;
    self:saveModeView();
    self.statusText = nil;
    EtherItemSearch.updateFurnitureTargets((self:trackingTargets()));
end

function EtherRadarPanel:drawDatas(y, item, alt)
    if y + self:getYScroll() + self.itemheight < 0 or y + self:getYScroll() >= self.height then return y + self.itemheight end
    EtherTheme.drawRowUnderlay(self, y, self.selected == item.index, alt, self.itemheight);
    local row = item.item;
    local full = fullId(row);
    local tex = checkTexture(full ~= nil and self.checked[full] ~= nil);
    if tex then self:drawTextureScaled(tex, 3, y + (self.itemheight - CHECK_W) / 2, CHECK_W, CHECK_W, 1, 1, 1, 1); end
    local furniture = type(row) == "table" and row.full ~= nil;
    local model = type(row) == "table" and row.key ~= nil;
    local text = (furniture or model) and (item.text .. "  [" .. full .. "]") or item.text;
    self:drawText(text, (furniture or model) and 25 or 44, y + 4, EtherTheme.text.r, EtherTheme.text.g, EtherTheme.text.b, 0.9, self.font);
    local texture = not furniture and not model and EtherTheme.itemTexture(row);
    if texture then
        self:drawTextureScaledAspect2(texture, 23, y + (self.itemheight - fontHeightSmall) / 2,
            fontHeightSmall, fontHeightSmall, 1, 1, 1, 1);
    end
    return y + self.itemheight;
end

function EtherRadarPanel:trackingActive()
    return EtherItemSearch.isMinimapEnabled() or EtherItemSearch.isWorldEnabled();
end

function EtherRadarPanel:setScanResult(n)
    local frame = EtherItemSearch.progress;
    local furniture = self.mode == "furniture";
    if frame ~= nil and frame.state == "error" then self.statusText = tr("UI_RadarPanel_ScanError");
    elseif frame ~= nil and frame.state == "timeout" then self.statusText = tr("UI_RadarPanel_ScanTimeout");
    elseif furniture and frame ~= nil and frame.stats ~= nil and frame.stats.columnLayers == 0 then
        self.statusText = tr("UI_Tracking_NoLoadedSquares");
    elseif n == 0 then self.statusText = tr(furniture and "UI_Tracking_NoFurniture" or "UI_ItemSearch_NoResults");
    else self.statusText = tr("UI_RadarPanel_StatusHits", {count=n}); end
end

function EtherRadarPanel:updateScanStatus()
    if self.mode == "vehicles" then return; end
    if not self:trackingActive() then return end
    local frame = EtherItemSearch.progress;if frame == nil then return end
    if frame.state == "running" then
        local stats = frame.stats or {};
        local key = self.mode == "furniture" and "UI_Tracking_FurnitureProgress" or "UI_RadarPanel_ScanProgress";
        if self.mode == "furniture" and EtherItemSearch.results ~= nil then key = "UI_Tracking_FurnitureRefresh"; end
        self.statusText = tr(key, {phase=tr(scanPhases[frame.phase] or "UI_RadarPanel_PhaseCoverage"),
            cells=math.floor(stats.cells or 0),items=math.floor(stats.items or 0),seconds=math.floor((stats.elapsedMs or 0)/1000)});
    elseif frame.state == "ready" then self:setScanResult(#(EtherItemSearch.results or {}));
    elseif frame.state == "error" or frame.state == "timeout" then self:setScanResult(0); end
end

function EtherRadarPanel:ensureScan()
    local targets, count = self:trackingTargets();
    if count == 0 then
        self.statusText = tr(self.mode == "furniture" and "UI_Tracking_SelectFurniture" or "UI_RadarPanel_SelectFirst");
        return false;
    end
    self.statusText = tr("UI_ItemSearch_Searching");
    self._scanHandle = EtherItemSearch.startScan(targets, false, function(n) self:setScanResult(n); end);
    return true;
end

function EtherRadarPanel:vehicleStatus()
    local _, count = self:trackingTargets();
    if count == 0 then return tr("UI_Tracking_SelectVehicle"); end
    if not self:trackingActive() then return tr("UI_Tracking_VehicleIdle", { count = count }); end
    local hits = EtherItemSearch.results or {};
    local n = #hits;
    if n == 0 then return tr("UI_Tracking_VehicleGone"); end
    local nearest;
    local player = getPlayer();
    if player ~= nil then
        local px, py = player:getX(), player:getY();
        for _, hit in ipairs(hits) do
            local d = math.sqrt((hit.x - px) ^ 2 + (hit.y - py) ^ 2);
            if nearest == nil or d < nearest then nearest = d; end
        end
    end
    local label = count > 1 and tr("UI_Tracking_VehicleMany", { count = count }) or (hits[1].name or "");
    return tr("UI_Tracking_VehicleStatus", { name = label, count = n, dist = math.floor((nearest or 0) + 0.5) });
end

function EtherRadarPanel:onDisplayToggled(checked, setter)
    if self.mode == "vehicles" then
        if checked then
            local targets, count = self:trackingTargets();
            if count == 0 then self.statusText = tr("UI_Tracking_SelectVehicle"); return end
            EtherItemSearch.setVehicleTargets(targets);
        end
        setter(checked);
    elseif self.mode == "furniture" then
        if checked then
            if self.furnitureCatalog == nil then
                self.statusText = tr(self.catalogStopped and "UI_Tracking_CatalogError" or "UI_Tracking_CatalogLoading"); return;
            end
            local targets,count = self:trackingTargets();
            if count == 0 then self.statusText = tr("UI_Tracking_SelectFurniture"); return end
            EtherItemSearch.updateFurnitureTargets(targets);
        end
        setter(checked);
    elseif not checked then
        setter(false);
    elseif self:ensureScan() then
        setter(true, self._scanHandle);
    end
    if not checked and not self:trackingActive() then self.statusText = nil; end
end

function EtherRadarPanel:onShowMapToggled(checked) self:onDisplayToggled(checked, EtherItemSearch.setMinimapEnabled); end
function EtherRadarPanel:onEspToggled(checked) self:onDisplayToggled(checked, EtherItemSearch.setItemEspEnabled); end

function EtherRadarPanel.layerModeTitle()
    return tr(layerTitles[EtherItemSearch.getLayerMode() + 1] or layerTitles[1]);
end

function EtherRadarPanel:refreshLayerLabel()
    if self.layerBtn then self.layerBtn.title = EtherRadarPanel.layerModeTitle(); end
end

function EtherRadarPanel:cycleLayerMode()
    EtherItemSearch.setLayerMode((EtherItemSearch.getLayerMode() + 1) % 3);
    self:refreshLayerLabel();
    if self.mode == "vehicles" then return; end
    if self:trackingActive() and EtherItemSearch.lastTargets ~= nil then
        EtherItemSearch.setTrackingTargets((self:trackingTargets()));
        self:ensureScan();
    end
end

function EtherRadarPanel:refreshWatchLabel()
    if self.listBtn ~= nil then self.listBtn.title = tr("UI_RadarPanel_OpenList", {n=self:watchlist().count()}); end
end

function EtherRadarPanel:loadWatchlist()
    local raw = type(getWatchlist) == "function" and getWatchlist() or "";
    EtherWatchlist.load(raw);
    local known, names = {}, {};
    for _, row in ipairs(self.itemList) do known[row.full] = true; end
    for i = 1, EtherWatchlist.count() do
        local name = EtherWatchlist.at(i);
        if known[name] then names[#names + 1] = name; end
    end
    if #names ~= EtherWatchlist.count() then
        EtherWatchlist.load(table.concat(names,";"));
        if type(setWatchlist) == "function" then setWatchlist(EtherWatchlist.encode()); end
    end
    self:refreshWatchLabel();
end

function EtherRadarPanel:onWatchlistChanged()
    local watch = self:watchlist();
    if self.mode == "furniture" then setFurnitureWatchlist(watch.encode());
    elseif self.mode == "vehicles" then setVehicleWatchlist(watch.encode());
    elseif type(setWatchlist) == "function" then setWatchlist(watch.encode()); end
    self:refreshWatchLabel();
    local targets, count = self:trackingTargets();
    if self.mode == "vehicles" then
        EtherItemSearch.setVehicleTargets(targets);
        self.statusText = count == 0 and tr("UI_Tracking_SelectVehicle") or nil;
    elseif self.mode == "furniture" then
        EtherItemSearch.updateFurnitureTargets(targets);
        if count == 0 then self.statusText = tr("UI_Tracking_SelectFurniture"); end
    elseif not self:trackingActive() or count == 0 then
        EtherItemSearch.setTrackingTargets(targets);
        self._scanHandle = nil;
        if self:trackingActive() then self.statusText = tr("UI_RadarPanel_WatchEmpty"); end
    else self:ensureScan(); end
end

function EtherRadarPanel:addCheckedToWatchlist()
    local watch = self:watchlist();
    local selected, added, rejected = 0,0,false;
    for id in pairs(self.datas.checked or {}) do
        selected = selected + 1;
        if not watch.contains(id) then
            local result = watch.toggle(id);
            if result == "added" then added = added + 1;
            elseif result == "full" then rejected = true; end
        end
    end
    self.datas.checked = {};
    if selected == 0 then self.statusText = tr("UI_RadarPanel_NothingChecked"); return end
    if added == 0 and not rejected then self.statusText = tr("UI_RadarPanel_AlreadyInList"); return end
    if rejected then self.statusText = tr("UI_RadarPanel_WatchFull"); end
    self:onWatchlistChanged();
end

function EtherRadarPanel:openWatchlist()
    local nameFor;
    if self.mode == "furniture" then
        nameFor = function(id)
            local row = self.furnitureCatalog and self.furnitureCatalog.bySprite[id];
            return row and row.name or tr("UI_Tracking_Unavailable", {id=id});
        end;
    elseif self.mode == "vehicles" then
        -- 清单存车型键 (Base.Van); 弹窗按当前已加载行翻显示名, 未加载的显示键本身
        nameFor = function(id)
            for _, row in ipairs(EtherItemSearch.vehicleRows or {}) do
                if row.key == id then return row.name; end
            end
            return id;
        end
    end
    EtherWatchlistPopup.open(function() self:onWatchlistChanged(); end, self:watchlist(), nameFor);
end

function EtherRadarPanel:selectVehicle(key)
    if self.mode ~= "vehicles" then return end
    self.vehicleSelection = key;
    self:saveModeView();
    self.statusText = nil;
    EtherItemSearch.setVehicleTargets((self:trackingTargets()));
end

function EtherRadarPanel.onListMouseDown(panel, list, x, y)
    local row = list:rowAt(x, y);
    local entry = list.items[row];
    local vehicles = panel.mode == "vehicles";
    local id = entry and fullId(entry.item);
    if x <= CHECK_HIT_W and id ~= nil then
        if list.checked[id] ~= nil then
            list.checked[id] = nil;
            if vehicles then EtherItemSearch.setVehicleTargets((panel:trackingTargets())); end
        else
            list.checked[id] = entry.text or id;
            list.selected = row;
            if vehicles then panel:selectVehicle(id); else panel:selectFurniture(id); end
        end
        return true;
    end
    ISScrollingListBox.onMouseDown(list, x, y);
    if id ~= nil then
        if vehicles then panel:selectVehicle(id); else panel:selectFurniture(id); end
    end
    return true;
end

local function button(panel, x, y, w, title, action)
    local btn = UIButton:new(x, y, w, EtherTheme.ctrlH, title, action, w);
    btn.fitTextHeight = true;
    btn:initialise();btn:instantiate();panel:addChild(btn);
    return btn;
end

local function entry(panel, x, y, w)
    local field = ISTextEntryBox:new("", x, y, w, EtherTheme.entryH);
    EtherTheme.styleEntry(field);field:initialise();field:instantiate();field:setClearButton(true);
    field.onTextChange = function()
        if panel.restoringQuery or panel.datas == nil then return end
        panel:applyFilter();
        panel:saveModeView();
    end;
    panel:addChild(field);
    return field;
end

function EtherRadarPanel:createChildren()
    ISPanel.createChildren(self);
    self.groups,self.texts = {},{};
    if self.localPlayer == nil then return end

    UIMap.ensureDrawFlags();
    local tm = getTextManager();
    local PAD, IP, GAP = 16, 10, EtherTheme.ctrlGap;
    local ctrlH, entryH = EtherTheme.ctrlH, EtherTheme.entryH;
    local boxW = self.width - PAD * 2;
    local innerX, innerW = PAD + IP, boxW - IP * 2;
    local sy = PAD;
    local nameT, idT = getTranslate("UI_RadarPanel_SearchName"),getTranslate("UI_RadarPanel_SearchId");
    local maxLabelW = math.floor(innerW * 0.4);
    local nlW = math.min(maxLabelW,tm:MeasureStringX(UIFont.Small, nameT));
    local ilW = math.min(maxLabelW,tm:MeasureStringX(UIFont.Small, idT));
    local entW = math.floor((innerW - nlW - ilW - GAP * 3) / 2);
    local twoRows = entW < 90;
    local rowH = entryH + GAP;
    local idX = twoRows and innerX or innerX + nlW + entW + GAP * 2;
    local idY = sy + IP + (twoRows and rowH or 0);
    self.searchName = entry(self, innerX + nlW + GAP, sy + IP, twoRows and innerW - nlW - GAP or entW);
    self.searchId = entry(self, idX + ilW + GAP, idY, twoRows and innerW - ilW - GAP or entW);
    local searchH = entryH + IP * 2 + (twoRows and rowH or 0);
    self:_text(innerX, sy + IP + EtherTheme.entryLabelDY, nameT);
    self:_text(idX, idY + EtherTheme.entryLabelDY, idT);
    self:_group(PAD, sy, boxW, searchH);

    local listY = sy + searchH + GAP;
    local actH = IP * 2 + (ctrlH + GAP) * 4 + fontHeightSmall;
    local actY = self.height - PAD - actH;
    local tabsY = actY + IP;
    local btnY = tabsY + ctrlH + GAP;
    -- 页签行: 三个模式 + 说明 = 4 等宽; 操作行: 3 个按钮, 列位置各自对齐
    local tabW = math.floor((innerW - GAP * 3) / 4);
    local btnW = math.floor((innerW - GAP * 2) / 3);
    for i, mode in ipairs(modes) do
        local modeId = mode;
        local tab = button(self, innerX + (i-1) * (tabW + GAP), tabsY, tabW, getTranslate(modeTitles[modeId]),
            function() self:setTrackingMode(modeId); end);
        tab.render = function(b)
            UIButton.render(b);
            if self.mode == modeId then
                local c = EtherTheme.sky;
                b:drawRect(4, b.height - 3, b.width - 8, 2, 1, c.r, c.g, c.b);
            end
        end;
    end
    self.helpBtn = button(self, innerX + (tabW + GAP) * 3, tabsY, tabW, getTranslate("UI_Tracking_Help"), function() self:toggleHelp(); end);
    self.addBtn = button(self, innerX, btnY, btnW, getTranslate("UI_RadarPanel_AddToList"), function() self:addCheckedToWatchlist(); end);
    self.listBtn = button(self, innerX + btnW + GAP, btnY, btnW, tr("UI_RadarPanel_OpenList", {n=0}), function() self:openWatchlist(); end);
    self.layerBtn = button(self, innerX + (btnW + GAP) * 2, btnY, btnW, EtherRadarPanel.layerModeTitle(), function() self:cycleLayerMode(); end);

    local cbY = btnY + ctrlH + GAP;
    local espY = cbY + ctrlH + GAP;
    self.showCb = UICheckbox:new(innerX, cbY, getTranslate("UI_ItemSearch_ShowOnMap"), EtherItemSearch.isMinimapEnabled(), function(v) self:onShowMapToggled(v); end);
    self.espCb = UICheckbox:new(innerX, espY, getTranslate("UI_RadarPanel_EspLines"), EtherItemSearch.isWorldEnabled(), function(v) self:onEspToggled(v); end);
    for _, cb in ipairs({self.showCb,self.espCb}) do
        cb:initialise();cb:instantiate();cb.width = innerW;self:addChild(cb);
    end
    self.statusX,self.statusY,self.statusW = innerX,espY + ctrlH + GAP,innerW;
    self:_group(PAD, actY, boxW, actH);

    self.datas = EtherFastList:new(PAD, listY, boxW, math.max(1, actY - GAP - listY));
    self.datas:initialise();self.datas:instantiate();
    self.datas.itemheight = EtherTheme.listItemH;
    self.datas.selected = 0;self.datas.joypadParent = self;self.datas.font = UIFont.NewSmall;
    self.datas.doDrawItem = self.drawDatas;self.datas.checked = {};
    self.datas.onMouseDown = function(list, x, y) return EtherRadarPanel.onListMouseDown(self, list, x, y); end;
    EtherTheme.styleList(self.datas);
    self:addChild(self.datas);
    self:initList();
    self:loadWatchlist();
    self:restoreModeView(EtherItemSearch.mode);
end

function EtherRadarPanel:new(x, y, width, height)
    local o = ISPanel:new(x, y, width, height);
    setmetatable(o, self);
    self.__index = self;
    o.background = true;
    o.backgroundColor = {r=0, g=0, b=0, a=0};
    o.borderColor = {r=0, g=0, b=0, a=0};
    o.moveWithMouse = true;
    o.workInGameText = getTranslate("UI_RadarPanel_WorkInGame");
    o.localPlayer = getPlayer();
    o.vehicleSelection = nil;
    return o;
end

function EtherRadarPanel:setVisible(visible)
    ISPanel.setVisible(self, visible);
    if EtherItemSearch.mode == "vehicles" then
        EtherItemSearch.setVehicleCatalogPanel(visible and self or nil);
    end
end
