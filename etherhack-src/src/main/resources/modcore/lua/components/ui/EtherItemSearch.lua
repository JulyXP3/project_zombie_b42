-- Item search controller: Java owns all loaded-layer traversal, source deltas and complete export.
if EtherItemSearch ~= nil and EtherItemSearch._handlers ~= nil then
    for name, fn in pairs(EtherItemSearch._handlers) do
        if Events[name] ~= nil then Events[name].Remove(fn); end
    end
end
if EtherItemSearch ~= nil then
    for _, hook in ipairs(EtherItemSearch._pickupHooks or {}) do
        -- Restore only our own wrapper; preserve later changes by other modules.
        if hook.owner[hook.key] == hook.wrapped then hook.owner[hook.key] = hook.previous; end
    end
end
EtherItemSearch = EtherItemSearch or {};
EtherItemSearch.results, EtherItemSearch.lastTargets, EtherItemSearch.progress = nil, nil, nil;
EtherItemSearch.mode, EtherItemSearch.views = "items", {};
-- 固定物品图层 (2026-12-17): 与当前「追踪」页签分离; itemResults 保存最近一次物品扫描结果,
-- 供地图/小地图的「显示物品」在非物品页签下继续显示与更新。
EtherItemSearch.itemResults = nil;
local itemLayerCursor, itemLayerScanX, itemLayerScanY, itemLayerLastAt = nil, nil, nil, 0;
local furnitureMap, furnitureLines = false, false;
local furnitureTargets, itemTargets;
local vehicleMap, vehicleLines = false, false;
local vehicleTargets, vehicleFrame, vehicleCatalogPanel, vehicleError;
EtherItemSearch.vehicleRows = nil;
local VEHICLE_COLLECT_MS = 100;
local vehicleNextCollectMs = 0;
EtherItemSearch.radius, EtherItemSearch.stepBudgetMs = 56, 3;
EtherItemSearch.debounceMs, EtherItemSearch.maxDebounceMs = 250, 1000;
EtherItemSearch.moveRefreshTiles, EtherItemSearch.moveRefreshMs = 2, 1000;
-- Vehicle-speed adaptation: sample recent travel, then shrink the relocation throttle so a fast
-- vehicle does not wait a full second between window updates.
EtherItemSearch.speedWindowMs, EtherItemSearch.speedFastTiles, EtherItemSearch.speedMidTiles = 500, 8, 4;
EtherItemSearch.moveThrottleFastMs, EtherItemSearch.moveThrottleMidMs = 250, 500;
-- Let an in-flight scan finish while the vehicle is still inside this many scan radii; restarting
-- before completion would starve the request forever and never publish a result.
EtherItemSearch.relocateTolerance = 2;
EtherItemSearch._speedSamples = {};
EtherItemSearch.patrolMs, EtherItemSearch.patrolCells = 1000, 128;
-- Layer preset (persisted): 0 = all loaded floors, 1 = current +-2, 2 = current only.
EtherItemSearch.layerMode = type(getItemScanLayerMode) == "function" and (getItemScanLayerMode() or 0) or 0;
EtherItemSearch.refreshPending, EtherItemSearch.lastChangeAt, EtherItemSearch.lastScanAt = false, 0, 0;
EtherItemSearch._cursor, EtherItemSearch._enableRequestHandle, EtherItemSearch._bounds = nil, nil, nil;
EtherItemSearch._generation = (EtherItemSearch._generation or 0) + 1;
EtherItemSearch._contributions, EtherItemSearch._contributionKeys, EtherItemSearch._patrolOffset = nil, nil, nil;
EtherItemSearch._dirty, EtherItemSearch._firstDirtyAt, EtherItemSearch._failed = {}, nil, false;
local handlers = {};
EtherItemSearch._handlers = handlers;
local sessionPlayer, sessionCell = nil, nil;

function EtherItemSearch.furnitureAvailable()
    return type(furnitureTrackingAvailable) == "function" and furnitureTrackingAvailable() == true;
end
local function furnitureInSession()
    return EtherItemSearch.furnitureAvailable() and sessionPlayer ~= nil and sessionPlayer == getPlayer() and sessionCell == getCell();
end
function EtherItemSearch.isMinimapEnabled()
    if EtherItemSearch.mode == "furniture" then return furnitureMap and furnitureInSession(); end
    if EtherItemSearch.mode == "vehicles" then return vehicleMap and EtherItemSearch.vehicleAvailable(); end
    return UIMap ~= nil and UIMap.drawItems == true;
end
function EtherItemSearch.isItemsMapEnabled()
    UIMap.ensureDrawFlags();
    return UIMap ~= nil and UIMap.drawItems == true;
end
function EtherItemSearch.isWorldEnabled()
    if EtherItemSearch.mode == "furniture" then return furnitureLines and furnitureInSession(); end
    if EtherItemSearch.mode == "vehicles" then return vehicleLines and EtherItemSearch.vehicleAvailable(); end
    return UIMap ~= nil and UIMap.drawItemEsp == true;
end
function EtherItemSearch.getLayerMode()
    if EtherItemSearch.mode == "furniture" then
        return type(getFurnitureScanLayerMode) == "function" and getFurnitureScanLayerMode() or 2;
    end
    if EtherItemSearch.mode == "vehicles" then
        return type(getVehicleScanLayerMode) == "function" and getVehicleScanLayerMode() or 0;
    end
    return EtherItemSearch.layerMode or 0;
end
function EtherItemSearch.setLayerMode(mode)
    if EtherItemSearch.mode == "furniture" then
        setFurnitureScanLayerMode(mode);
    elseif EtherItemSearch.mode == "vehicles" then
        setVehicleScanLayerMode(mode);
        EtherItemSearch.results = nil;
        vehicleNextCollectMs = 0;    else
        EtherItemSearch.layerMode = mode;
        if type(setItemScanLayerMode) == "function" then setItemScanLayerMode(mode); end
    end
end
local function enabled() return EtherItemSearch.isMinimapEnabled() or EtherItemSearch.isWorldEnabled(); end
function EtherItemSearch.vehicleAvailable()
    return type(vehicleTrackCollect) == "function" and getPlayer() ~= nil and getCell() ~= nil;
end
local function finite(v) return type(v) == "number" and v == v and math.abs(v) < math.huge; end
local function tr(key) if type(getTranslate) == "function" then return getTranslate(key); end return key; end
local floorLabels, floorNumberText, basementNumberText = {}, nil, nil;
function EtherItemSearch.refreshFloorLabels()
    local upper, lower = tr("UI_RadarPanel_FloorNumber"), tr("UI_RadarPanel_BasementNumber");
    if upper ~= floorNumberText or lower ~= basementNumberText then
        floorLabels, floorNumberText, basementNumberText = {}, upper, lower;
    end
end
function EtherItemSearch.floorLabel(z)
    if not finite(z) then return ""; end
    z = math.floor(z);if z < -32 or z > 31 then return ""; end
    local text = floorLabels[z];
    if text == nil then
        local number = z >= 0 and z+1 or -z;
        local template = z >= 0 and floorNumberText or basementNumberText;
        text = string.gsub(template,"{n}",tostring(number));floorLabels[z] = text;
    end
    return text;
end
EtherItemSearch.refreshFloorLabels();

local function noteSpeed(x, y, now)
    if not finite(x) or not finite(y) then return; end
    local samples = EtherItemSearch._speedSamples;
    samples[#samples + 1] = {x=x, y=y, at=now};
    local cutoff = now - EtherItemSearch.speedWindowMs;
    while #samples > 2 and samples[1].at < cutoff do table.remove(samples, 1) end
end
function EtherItemSearch.moveThrottleMs()
    local samples = EtherItemSearch._speedSamples;
    if #samples < 2 then return EtherItemSearch.moveRefreshMs; end
    local first, last = samples[1], samples[#samples];
    local dt = last.at - first.at;
    if dt <= 0 then return EtherItemSearch.moveRefreshMs; end
    local dx, dy = last.x - first.x, last.y - first.y;
    local tilesPerSecond = math.sqrt(dx * dx + dy * dy) * 1000 / dt;
    if tilesPerSecond >= EtherItemSearch.speedFastTiles then return EtherItemSearch.moveThrottleFastMs; end
    if tilesPerSecond >= EtherItemSearch.speedMidTiles then return EtherItemSearch.moveThrottleMidMs; end
    return EtherItemSearch.moveRefreshMs;
end
local function copyTargets(source)
    local out = {}; for key, value in pairs(source or {}) do if value == true then out[key] = true; end end
    return out;
end
-- 后台物品层目标: 物品页签沿用的 itemTargets, 缺失时回退持久化的物品追踪清单。
local function itemLayerTargetsNow()
    if itemTargets ~= nil then return itemTargets; end
    if type(getWatchlist) == "function" and EtherWatchlist ~= nil and type(EtherWatchlist.new) == "function" then
        local raw = getWatchlist() or "";
        if raw ~= "" then
            local watch = EtherWatchlist.new();
            watch.load(raw);
            if watch.count() > 0 then return watch.targets(); end
        end
    end
    return nil;
end
local function targetsEqual(a, b)
    if a == nil or b == nil then return false; end
    for key, value in pairs(a) do if value == true and b[key] ~= true then return false; end end
    for key, value in pairs(b) do if value == true and a[key] ~= true then return false; end end
    return true;
end
local function boundsAround(player)
    local x, y, r = math.floor(player:getX()), math.floor(player:getY()), EtherItemSearch.radius;
    return {cx=x,cy=y,radius=r,x1=x-r,x2=x+r,y1=y-r,y2=y+r};
end
local function contains(b, x, y) return b ~= nil and x >= b.x1 and x <= b.x2 and y >= b.y1 and y <= b.y2; end
local function noteChange()
    local now = getTimestampMs();
    EtherItemSearch.refreshPending, EtherItemSearch.lastChangeAt = true, now;
    EtherItemSearch._firstDirtyAt = EtherItemSearch._firstDirtyAt or now;
end
local function markSquare(x, y, z)
    if not enabled() or EtherItemSearch.lastTargets == nil or EtherItemSearch._failed then return; end
    if not finite(x) or not finite(y) or not finite(z) then return; end
    x, y, z = math.floor(x), math.floor(y), math.floor(z);
    if z < -32 or z > 31 then return; end
    local cur = EtherItemSearch._cursor;
    local b = cur ~= nil and cur.bounds or EtherItemSearch._bounds;
    if not contains(b, x, y) then return; end
    EtherItemSearch._dirty[x .. ":" .. y .. ":" .. z] = {x=x,y=y,z=z}; noteChange();
end
local function failure(cur, frame)
    EtherItemSearch._cursor, EtherItemSearch._enableRequestHandle = nil, nil;
    EtherItemSearch._failed = true; EtherItemSearch.progress = frame;
    -- A failed refresh must not keep showing the previous snapshot as if it were current.
    EtherItemSearch.results, EtherItemSearch.resultVersion, EtherItemSearch.resultCollectedAt = nil, nil, nil;
    if EtherItemSearch.mode == "items" then EtherItemSearch.itemResults = nil; end
    if cur ~= nil and cur.onDone ~= nil then cur.onDone(0, frame.stats); end
end
local function mergeDirty(batch, source)
    for key, value in pairs(source or {}) do batch[key] = value; end
end
local function beginScan(targets, silent, onDone, mode, dirty)
    local player, cell = getPlayer(), getCell();
    if player == nil or cell == nil then EtherItemSearch.clear(); if onDone ~= nil then onDone(0,nil); end return; end
    local copied = copyTargets(targets);
    local sameScope = sessionPlayer == player and sessionCell == cell and targetsEqual(copied, EtherItemSearch.lastTargets);
    local batch = {};
    if sameScope then
        local previous = EtherItemSearch._cursor;
        -- Detached batches are acknowledged only by READY. A replaced request must replay them.
        if previous ~= nil then mergeDirty(batch, previous.dirty); end
        mergeDirty(batch, dirty);
        mergeDirty(batch, EtherItemSearch._dirty);
    end
    if not sameScope then
        EtherItemSearch.results, EtherItemSearch.resultVersion, EtherItemSearch.resultCollectedAt = nil, nil, nil;
        if EtherItemSearch.mode == "items" then EtherItemSearch.itemResults = nil; end
    end
    EtherItemSearch._generation = EtherItemSearch._generation + 1;
    local b = (mode == "full" or mode == "move" or EtherItemSearch._bounds == nil) and boundsAround(player) or EtherItemSearch._bounds;
    local cur = {version=EtherItemSearch._generation,player=player,cell=cell,mode=mode,bounds=b,
        startedAt=getTimestampMs(),silent=silent,onDone=onDone,dirty=batch};
    sessionPlayer, sessionCell = player, cell;
    EtherItemSearch.lastTargets, EtherItemSearch._failed = copied, false;
    EtherItemSearch.refreshPending, EtherItemSearch._firstDirtyAt, EtherItemSearch._dirty = false, nil, {};
    EtherItemSearch._enableRequestHandle = nil;
    local begin = itemScanBegin;
    if EtherItemSearch.mode == "furniture" then begin = furnitureScanBegin; end
    if type(begin) ~= "function" or type(itemScanStep) ~= "function" then
        failure(cur,{state="error",phase="done",error="tracking API unavailable"}); return;
    end
    local layerMode = EtherItemSearch.getLayerMode();
    local patrolDue = mode ~= "full" and (mode == "patrol"
        or cur.startedAt-(EtherItemSearch._lastPatrolAt or EtherItemSearch.lastScanAt) >= EtherItemSearch.patrolMs);
    cur.patrolCells = patrolDue and EtherItemSearch.patrolCells or 0;
    local ok, ticket = pcall(begin, copied, mode, EtherItemSearch.radius, batch, cur.patrolCells, layerMode);
    if not ok or ticket == nil or ticket <= 0 then failure(cur,{state="error",phase="done",error=tostring(ticket)}); return; end
    cur.ticket = ticket; EtherItemSearch._cursor = cur;
    EtherItemSearch.progress = {state="running",phase="coverage",ticket=ticket,stats={}};
    if mode == "full" or mode == "move" then
        EtherItemSearch._scanX, EtherItemSearch._scanY = b.cx, b.cy;
        EtherItemSearch._lastPriorityAt = cur.startedAt;
    end
    if mode == "full" then EtherItemSearch._lastPatrolAt = cur.startedAt; end
    EtherItemSearch._playerZ = math.floor(player:getZ());
    return cur.version;
end
function EtherItemSearch.startScan(targets, silent, onDone)
    local handle = beginScan(targets, silent, onDone, "full", nil);
    EtherItemSearch._enableRequestHandle = handle; return handle;
end
function EtherItemSearch.stepScan()
    local cur = EtherItemSearch._cursor; if cur == nil then return; end
    EtherItemSearch._enableRequestHandle = nil;
    if cur.version ~= EtherItemSearch._generation or cur.player ~= getPlayer() or cur.cell ~= getCell() then EtherItemSearch.clear(); return; end
    local player = cur.player;
    local driftX, driftY = math.abs(math.floor(player:getX())-cur.bounds.cx), math.abs(math.floor(player:getY())-cur.bounds.cy);
    local tolerance = EtherItemSearch.radius * (EtherItemSearch.relocateTolerance or 1);
    if cur.bounds.radius ~= EtherItemSearch.radius
        or driftX > tolerance or driftY > tolerance then
        beginScan(EtherItemSearch.lastTargets,cur.silent,cur.onDone,"move",EtherItemSearch._dirty); return;
    end
    local ok, frame = pcall(itemScanStep, cur.ticket, EtherItemSearch.stepBudgetMs);
    if not ok or type(frame) ~= "table" then failure(cur,{state="error",phase="done",error=tostring(frame)}); return; end
    EtherItemSearch.progress = frame; cur.phase = frame.phase;
    if frame.state == "running" then return; end
    if frame.state == "error" or frame.state == "timeout" then failure(cur,frame); return; end
    if frame.state ~= "ready" or type(frame.results) ~= "table" then
        failure(cur,{state="error",phase=frame.phase,error=frame.error or "incomplete scan delivery"}); return;
    end
    EtherItemSearch.results, EtherItemSearch._bounds = frame.results, frame.window or cur.bounds;
    if EtherItemSearch.mode == "items" then EtherItemSearch.itemResults = frame.results; end
    EtherItemSearch.lastScanAt = getTimestampMs();
    EtherItemSearch.resultVersion, EtherItemSearch.resultCollectedAt = cur.version, EtherItemSearch.lastScanAt;
    if (cur.patrolCells or 0) > 0 then EtherItemSearch._lastPatrolAt = EtherItemSearch.lastScanAt; end
    EtherItemSearch._cursor = nil;
    if cur.onDone ~= nil then cur.onDone(#frame.results, frame.stats); end
end
function EtherItemSearch.requestRefresh()
    if not enabled() or EtherItemSearch.lastTargets == nil or EtherItemSearch._failed then return; end
    local player = getPlayer();if player ~= nil then markSquare(player:getX(),player:getY(),player:getZ()); end
    noteChange();
end
-- Resolve ownership, not contents: no recursive bag scan and no persistent item/container references.
local function sourceMethod(object, name)
    if object == nil then return nil; end
    local ok, value = pcall(function()
        local fn = object[name];
        if fn ~= nil then return fn(object); end
    end);
    if ok then return value; end
end
local function sourcePosition(source)
    local pending, seen, count = {source}, {}, 0;
    local links = {"getSourceGrid","getContainer","getContainingItem","getParent","getVehicle",
        "getOwner","getVehiclePart","getWorldItem","getSquare"};
    while #pending > 0 and count < 16 do
        local object = table.remove(pending);
        if object ~= nil and not seen[object] then
            seen[object], count = true, count + 1;
            local x, y, z = sourceMethod(object,"getX"), sourceMethod(object,"getY"), sourceMethod(object,"getZ");
            if finite(x) and finite(y) and finite(z) then return {x=x,y=y,z=z}; end
            -- Exact square/world item/vehicle ownership takes precedence over the fallback sourceGrid.
            for i = 1, #links do
                local owner = sourceMethod(object,links[i]);
                if owner ~= nil and not seen[owner] then pending[#pending+1] = owner; end
            end
        end
    end
end
local function markPosition(position)
    if position ~= nil then markSquare(position.x,position.y,position.z); end
end
local function markSource(source)
    local position = sourcePosition(source);
    if position ~= nil then markPosition(position);return true; end
    return false;
end
local function observesPickups()
    return EtherItemSearch.mode == "items" and enabled() and EtherItemSearch.lastTargets ~= nil and not EtherItemSearch._failed;
end
local pickupHooks = {};
EtherItemSearch._pickupHooks = pickupHooks;
local function installPickupObserver(owner, key, kind)
    if owner == nil or type(owner[key]) ~= "function" then return; end
    for _, hook in ipairs(pickupHooks) do
        if hook.owner == owner and hook.key == key and owner[key] == hook.wrapped then return; end
    end
    local previous = owner[key];
    local wrapped;
    if kind == "transfer" then
        -- The vanilla shared transfer returns one InventoryItem. Keep that return value and every argument.
        wrapped = function(self, character, value, source, target, dropSquare, ...)
            if not observesPickups() then return previous(self,character,value,source,target,dropSquare,...); end
            local beforeSource, beforeTarget = sourcePosition(source), sourcePosition(target);
            local result = previous(self,character,value,source,target,dropSquare,...);
            markPosition(beforeSource);markPosition(beforeTarget);
            markSource(source);markSource(target);markSource(dropSquare);
            -- A vehicle source need not have a static square; even an unresolved owner needs one refresh.
            noteChange();
            return result;
        end;
    elseif kind == "clientTransfer" then
        -- B42 client transactions skip the shared helper in perform(); the action still retains both owners.
        wrapped = function(self, ...)
            if not observesPickups() then return previous(self,...); end
            local source,target = self.srcContainer,self.destContainer;
            local beforeSource,beforeTarget = sourcePosition(source),sourcePosition(target);
            local result = previous(self,...);
            markPosition(beforeSource);markPosition(beforeTarget);
            markSource(source);markSource(target);noteChange();
            return result;
        end;
    else
        wrapped = function(self, ...)
            if not observesPickups() then return previous(self,...); end
            local before = {};
            for _, queued in ipairs(self.queueList or {}) do
                for _, placed in ipairs(queued.items or {}) do before[#before+1] = sourcePosition(placed); end
            end
            local beforeItem = sourcePosition(self.item);if beforeItem ~= nil then before[#before+1] = beforeItem; end
            local beforeTarget = sourcePosition(self.destContainer);
            local result = previous(self,...);
            for _, position in ipairs(before) do markPosition(position); end
            markPosition(beforeTarget);markSource(self.destContainer);noteChange();
            return result;
        end;
    end
    pickupHooks[#pickupHooks+1] = {owner=owner,key=key,previous=previous,wrapped=wrapped};
    owner[key] = wrapped;
end
local function installPickupObservers()
    installPickupObserver(ISTransferAction,"transferItem","transfer");
    installPickupObserver(ISInventoryTransferAction,"perform","clientTransfer");
    installPickupObserver(ISGrabItemAction,"perform","ground");
end
local function onSquareChanged(square)
    if square ~= nil then markSquare(square:getX(),square:getY(),square:getZ()); end
end
local function onObjectChanged(obj)
    if EtherItemSearch.mode == "furniture" then
        if enabled() and obj ~= nil then markSquare(obj:getX(),obj:getY(),obj:getZ()); end
    elseif observesPickups() then markSource(obj); end
end
local function onInventoryWindowChanged(page, stage)
    if not observesPickups() or (stage ~= nil and stage ~= "end") then return; end
    local player = getPlayer();if player == nil then return; end
    markSquare(player:getX(),player:getY(),player:getZ());
    page = page or (type(getPlayerLoot) == "function" and getPlayerLoot(0) or nil);
    if page ~= nil and page.backpacks ~= nil then
        for _, entry in ipairs(page.backpacks) do
            local container = entry.inventory;
            if container ~= nil then markSource(container); end
        end
    end
end
local function onContainerUpdate(source)
    if not observesPickups() then return; end
    if not markSource(source) then onInventoryWindowChanged(); end
end
local function tryDirtyRefresh(now, moveDue)
    if EtherItemSearch.refreshPending and (now-EtherItemSearch.lastChangeAt >= EtherItemSearch.debounceMs
        or now-(EtherItemSearch._firstDirtyAt or now) >= EtherItemSearch.maxDebounceMs) then
        local dirty = EtherItemSearch._dirty;
        beginScan(EtherItemSearch.lastTargets,true,nil,moveDue and "move" or "dirty",dirty);return true;
    end
    return false;
end
function EtherItemSearch.refresh()
    if not enabled() or EtherItemSearch._failed or EtherItemSearch.lastTargets == nil or EtherItemSearch._cursor ~= nil then return; end
    local player = getPlayer();if player == nil then return; end
    local now = getTimestampMs();
    local dx,dy = math.floor(player:getX())-(EtherItemSearch._scanX or math.floor(player:getX())),math.floor(player:getY())-(EtherItemSearch._scanY or math.floor(player:getY()));
    local moveDue = dx*dx+dy*dy >= EtherItemSearch.moveRefreshTiles^2 and now-(EtherItemSearch._lastPriorityAt or 0) >= EtherItemSearch.moveRefreshMs;
    tryDirtyRefresh(now,moveDue);
end
local function onPlayerUpdate(player)
    installPickupObservers(); -- Vanilla action classes may have loaded after this module.
    local current, cell = getPlayer(), getCell();
    local changedWorld = current ~= sessionPlayer or cell ~= sessionCell;
    if (EtherItemSearch.mode == "furniture" and (changedWorld or not EtherItemSearch.furnitureAvailable()))
            or (changedWorld and sessionCell ~= nil and EtherItemSearch.mode == "vehicles") then
        EtherItemSearch.resetTrackingSession();
    end
    if current ~= sessionPlayer or cell ~= sessionCell then
        EtherItemSearch.clear();sessionPlayer,sessionCell = current,cell;
    end
    if player == nil or player ~= current then return; end
    if EtherItemSearch.mode == "vehicles" then
        EtherItemSearch.vehicleTick(player);
        EtherItemSearch.itemLayerTick(player);
        return;
    end
    EtherItemSearch.stepScan();
    -- 家具页签也使用同一 ItemScanRuntime：主扫描空闲时穿插一次固定物品层的后台扫描，
    -- 扫描在途时保持 itemLayerCursor，下一帧继续；完成后继续家具主扫描。
    if EtherItemSearch.mode == "furniture" and EtherItemSearch._cursor == nil then
        EtherItemSearch.itemLayerTick(player);
        if itemLayerCursor ~= nil then return; end
    end
    if not enabled() or EtherItemSearch.lastTargets == nil or EtherItemSearch._failed then return; end
    if EtherItemSearch.mode == "items" then
        local size = player:getInventory():getItems():size();
        if EtherItemSearch._invSize ~= nil and size ~= EtherItemSearch._invSize then markSquare(player:getX(),player:getY(),player:getZ()); end
        EtherItemSearch._invSize = size;
    end
    local z = math.floor(player:getZ());
    if EtherItemSearch._playerZ ~= nil and z ~= EtherItemSearch._playerZ then noteChange(); end
    EtherItemSearch._playerZ = z;
    if EtherItemSearch._cursor ~= nil then return; end
    local now = getTimestampMs();
    noteSpeed(player:getX(), player:getY(), now);
    local dx,dy = math.floor(player:getX())-(EtherItemSearch._scanX or math.floor(player:getX())),math.floor(player:getY())-(EtherItemSearch._scanY or math.floor(player:getY()));
    local moveDue = dx*dx+dy*dy >= EtherItemSearch.moveRefreshTiles^2 and now-(EtherItemSearch._lastPriorityAt or 0) >= EtherItemSearch.moveThrottleMs();
    if tryDirtyRefresh(now,moveDue) then return; end
    if moveDue then
        beginScan(EtherItemSearch.lastTargets,true,nil,"move",EtherItemSearch._dirty);return;
    end
    if now-(EtherItemSearch._lastPatrolAt or EtherItemSearch.lastScanAt) >= EtherItemSearch.patrolMs then
        EtherItemSearch._lastPatrolAt = now;beginScan(EtherItemSearch.lastTargets,true,nil,"patrol",nil);
    end
end
function EtherItemSearch.clear()
    if type(itemScanCancel) == "function" then itemScanCancel(); end
    EtherItemSearch.results, EtherItemSearch.lastTargets, EtherItemSearch.progress = nil,nil,nil;
    EtherItemSearch._cursor, EtherItemSearch._bounds, EtherItemSearch._enableRequestHandle = nil,nil,nil;
    EtherItemSearch._generation = EtherItemSearch._generation + 1;
    EtherItemSearch._dirty, EtherItemSearch._failed = {},false;
    EtherItemSearch.refreshPending, EtherItemSearch._firstDirtyAt = false,nil;
    EtherItemSearch._scanX, EtherItemSearch._scanY, EtherItemSearch._invSize, EtherItemSearch._playerZ = nil,nil,nil,nil;
    EtherItemSearch._speedSamples = {};
    EtherItemSearch._lastPriorityAt, EtherItemSearch._lastPatrolAt = nil,nil;
    EtherItemSearch.resultVersion, EtherItemSearch.resultCollectedAt = nil,nil;
    sessionPlayer,sessionCell = nil,nil;
end
function EtherItemSearch.vehicleTick(player)
    local now = getTimestampMs();
    local collectCatalog = EtherItemSearch.vehicleRows == nil and vehicleCatalogPanel ~= nil
        and vehicleCatalogPanel:isReallyVisible();
    local collectHits = vehicleTargets ~= nil and enabled() and now >= vehicleNextCollectMs;
    if not collectCatalog and not collectHits then return; end
    if collectHits then vehicleNextCollectMs = now + VEHICLE_COLLECT_MS; end
    if vehicleFrame == nil then vehicleFrame = {}; end
    local ok, err = pcall(vehicleTrackCollect, vehicleFrame, collectHits and vehicleTargets or nil,
        EtherItemSearch.getLayerMode(), collectCatalog, player:getX(), player:getY(), player:getZ());
    if not ok then
        if vehicleError ~= tostring(err) then
            vehicleError = tostring(err);
            print("[modcore] 载具采集失败: " .. vehicleError);
        end
        if collectHits then EtherItemSearch.results = nil; end
        return;
    end
    if collectCatalog then
        EtherItemSearch.vehicleRows = vehicleFrame.rows;
    end
    if collectHits then
        local hits = vehicleFrame.hits;
        for _, hit in ipairs(hits) do hit.count, hit.label = 1, hit.name; end
        EtherItemSearch.results = hits;
    end
end

-- 固定物品层后台收集 (2026-12-17): 当前不在物品页签时仍为「显示物品」层收集。
-- 车辆页签的车辆采集不走 ItemScanRuntime, 可直接穿插; 家具页签由 onPlayerUpdate
-- 在主扫描 _cursor 为空时调用, 避免占用/覆盖家具主扫描的 ticket.
function EtherItemSearch.itemLayerTick(player)
    if EtherItemSearch.mode ~= "furniture" and EtherItemSearch.mode ~= "vehicles" then return; end
    if not EtherItemSearch.isItemsMapEnabled() then
        itemLayerCursor = nil;
        return;
    end
    local targets = itemLayerTargetsNow();
    if targets == nil then
        EtherItemSearch.itemResults = nil;
        itemLayerCursor = nil;
        return;
    end
    local now = getTimestampMs();
    local cur = itemLayerCursor;
    if cur ~= nil then
        if cur.player ~= player or cur.cell ~= getCell() then
            itemLayerCursor = nil;
            cur = nil;
        else
            local ok, frame = pcall(itemScanStep, cur.ticket, EtherItemSearch.stepBudgetMs);
            if not ok or type(frame) ~= "table" then
                itemLayerCursor = nil;
                return;
            end
            if frame.state == "running" then return; end
            itemLayerCursor = nil;
            if frame.state == "ready" and type(frame.results) == "table" then
                EtherItemSearch.itemResults = frame.results;
                itemLayerScanX, itemLayerScanY = cur.bx, cur.by;
                itemLayerLastAt = now;
            end
        end
    end
    local px, py = math.floor(player:getX()), math.floor(player:getY());
    local moved = itemLayerScanX == nil
        or (px - itemLayerScanX) ^ 2 + (py - itemLayerScanY) ^ 2 >= EtherItemSearch.moveRefreshTiles ^ 2;
    local patrolDue = not moved and EtherItemSearch.itemResults ~= nil
        and now - itemLayerLastAt >= EtherItemSearch.patrolMs;
    if EtherItemSearch.itemResults ~= nil and not moved and not patrolDue then return; end
    local scanMode = EtherItemSearch.itemResults == nil and "full" or (patrolDue and "patrol" or "move");
    local patrolCells = patrolDue and EtherItemSearch.patrolCells or 0;
    local ok, ticket = pcall(itemScanBegin, copyTargets(targets), scanMode, EtherItemSearch.radius, {},
        patrolCells, EtherItemSearch.layerMode or 0);
    if not ok or type(ticket) ~= "number" or ticket <= 0 then return; end
    itemLayerCursor = { ticket = ticket, player = player, cell = getCell(), bx = px, by = py };
end

function EtherItemSearch.setVehicleCatalogPanel(panel)
    vehicleCatalogPanel = panel;
end
-- Preserve a paused selection in this world, while invalidating its old request and visible snapshot.
function EtherItemSearch.setTrackingTargets(targets)
    local copied = copyTargets(targets);
    EtherItemSearch.clear();
    sessionPlayer,sessionCell = getPlayer(),getCell();
    for _, selected in pairs(copied) do
        if selected == true then EtherItemSearch.lastTargets = copied;break; end
    end
end
local function displayTargets()
    if EtherItemSearch.mode == "furniture" then return furnitureTargets; end
    if EtherItemSearch.mode == "vehicles" then return vehicleTargets; end
    if EtherWatchlist ~= nil and EtherWatchlist.count() > 0 then return EtherWatchlist.targets(); end
    return EtherItemSearch.lastTargets or itemTargets;
end
function EtherItemSearch.setMode(mode)
    if mode == "furniture" and (not EtherItemSearch.furnitureAvailable() or getPlayer() == nil or getCell() == nil) then return false; end
    if mode == "vehicles" and not EtherItemSearch.vehicleAvailable() then return false; end
    if mode == EtherItemSearch.mode then return true; end
    if EtherItemSearch.mode == "vehicles" then
        EtherItemSearch.setVehicleCatalogPanel(nil);
    end
    if EtherItemSearch.mode == "items" then itemTargets = EtherItemSearch.lastTargets; end
    EtherItemSearch.clear();
    EtherItemSearch.mode = mode;
    sessionPlayer,sessionCell = getPlayer(),getCell();
    local targets = displayTargets();
    if mode == "items" then itemTargets=nil; EtherItemSearch.lastTargets=targets; end
    if mode ~= "vehicles" and enabled() and targets ~= nil then EtherItemSearch.startScan(targets,true,nil); end
    return true;
end
function EtherItemSearch.updateFurnitureTargets(targets)
    local same = (targets == nil and furnitureTargets == nil) or targetsEqual(targets,furnitureTargets);
    if same then return end
    furnitureTargets = targets ~= nil and copyTargets(targets) or nil;
    EtherItemSearch.clear();
    sessionPlayer,sessionCell = getPlayer(),getCell();
    if enabled() and furnitureTargets ~= nil then EtherItemSearch.startScan(furnitureTargets,true,nil); end
end
function EtherItemSearch.setVehicleTargets(targets)
    local copied = targets ~= nil and copyTargets(targets) or nil;
    local hasAny = false;
    for _ in pairs(copied or {}) do hasAny = true; break; end
    if not hasAny then copied = nil; end
    if vehicleTargets == copied or (vehicleTargets ~= nil and copied ~= nil and targetsEqual(vehicleTargets, copied)) then return; end
    vehicleTargets = copied;
    EtherItemSearch.results = nil;
    vehicleNextCollectMs = 0;
end
function EtherItemSearch.resetTrackingSession()
    EtherItemSearch.clear();
    EtherItemSearch.mode = "items";
    itemTargets,furnitureTargets = nil,nil;
    furnitureMap,furnitureLines = false,false;
    vehicleMap,vehicleLines = false,false;
    vehicleTargets,vehicleFrame,vehicleCatalogPanel,vehicleError = nil,nil,nil,nil;
    vehicleNextCollectMs = 0;
    EtherItemSearch.vehicleRows = nil;
    EtherItemSearch.itemResults = nil;
    itemLayerCursor, itemLayerScanX, itemLayerScanY, itemLayerLastAt = nil, nil, nil, 0;
    EtherItemSearch.views = {};
end
local function resumeTracking(wasEnabled, requestHandle)
    if EtherItemSearch.mode == "vehicles" then return; end
    if enabled() and (not wasEnabled or EtherItemSearch._failed) then
        local targets = displayTargets();
        if targets == nil then return; end
        local cur = EtherItemSearch._cursor;
        if requestHandle ~= nil and requestHandle == EtherItemSearch._enableRequestHandle and cur ~= nil
            and cur.version == requestHandle and cur.version == EtherItemSearch._generation and cur.mode == "full"
            and cur.player == getPlayer() and cur.cell == getCell()
            and targetsEqual(targets,EtherItemSearch.lastTargets) then
            EtherItemSearch._enableRequestHandle = nil;return;
        end
        EtherItemSearch.startScan(targets,true,nil);
    end
end
function EtherItemSearch.setMinimapEnabled(value,requestHandle)
    UIMap.ensureDrawFlags();local wasEnabled = enabled();
    if EtherItemSearch.mode == "furniture" then
        furnitureMap = value and furnitureTargets ~= nil and EtherItemSearch.furnitureAvailable();
        if not enabled() then EtherItemSearch.clear();sessionPlayer,sessionCell=getPlayer(),getCell(); end
    elseif EtherItemSearch.mode == "vehicles" then
        vehicleMap = value and vehicleTargets ~= nil and EtherItemSearch.vehicleAvailable();
        if not enabled() then EtherItemSearch.results = nil;
        elseif not wasEnabled then vehicleNextCollectMs = 0; end
    else
        UIMap.drawItems = value;setMapDrawItems(value);
    end
    if not value then EtherItemSearch._enableRequestHandle = nil; end
    if value then resumeTracking(wasEnabled,requestHandle); end
end
function EtherItemSearch.setItemEspEnabled(value,requestHandle)
    UIMap.ensureDrawFlags();local wasEnabled = enabled();
    if EtherItemSearch.mode == "furniture" then
        furnitureLines = value and furnitureTargets ~= nil and EtherItemSearch.furnitureAvailable();
        if not enabled() then EtherItemSearch.clear();sessionPlayer,sessionCell=getPlayer(),getCell(); end
    elseif EtherItemSearch.mode == "vehicles" then
        vehicleLines = value and vehicleTargets ~= nil and EtherItemSearch.vehicleAvailable();
        if not enabled() then EtherItemSearch.results = nil;
        elseif not wasEnabled then vehicleNextCollectMs = 0; end
    else
        UIMap.drawItemEsp = value;
    end
    if not value then EtherItemSearch._enableRequestHandle = nil; end
    if value then resumeTracking(wasEnabled,requestHandle); end
end

--*********************************************************
--* 固定物品图层 (2026-12-17, 参考 pz_power d7735bd/deef2e4):
--* 地图页「显示物品」/小地图「物品」只开关物品标记层, 不随「追踪」页签模式变化。
--*********************************************************
function EtherItemSearch.setItemsMapEnabled(value)
    UIMap.ensureDrawFlags();
    value = value and true or false;
    if EtherItemSearch.mode == "items" then
        EtherItemSearch.setMinimapEnabled(value);
    else
        UIMap.drawItems = value;
        if type(setMapDrawItems) == "function" then setMapDrawItems(value); end
    end
    if not value then
        EtherItemSearch.itemResults = nil;
        itemLayerCursor = nil;
    end
    itemLayerScanX, itemLayerScanY = nil, nil;
end
function EtherItemSearch.itemsLayerHits()
    if EtherItemSearch.mode == "items" then return EtherItemSearch.results or EtherItemSearch.itemResults; end
    return EtherItemSearch.itemResults;
end
installPickupObservers();
handlers.OnPlayerUpdate = onPlayerUpdate;
handlers.OnRefreshInventoryWindowContainers = onInventoryWindowChanged;
handlers.OnContainerUpdate = onContainerUpdate;
handlers.OnObjectAdded, handlers.OnObjectAboutToBeRemoved = onObjectChanged,onObjectChanged;
handlers.LoadGridsquare = onSquareChanged;
handlers.LoadChunk = function() if enabled() and EtherItemSearch.lastTargets ~= nil and not EtherItemSearch._failed then noteChange(); end end;
handlers.OnMainMenuEnter = EtherItemSearch.resetTrackingSession;
for name, fn in pairs(handlers) do if Events[name] ~= nil then Events[name].Remove(fn);Events[name].Add(fn); end end
if type(itemScanCancel) == "function" then itemScanCancel(); end

function isMapDrawItemEsp()
    UIMap.ensureDrawFlags();
    return UIMap.drawItemEsp and true or false;
end

--*********************************************************
--* 世界标记 (ESP): 搜索结果存续期间, 把每个命中位置画在世界画面上
--* 开关: UIMap.drawItemEsp (ESP 页「物品雷达」勾选 / 雷达页「ESP 画线追踪」, 会话级默认关)
--* 通道: Events.OnPostUIDraw 逐帧事件 —— 与 Java 版 ESP (EtherAPI.updateVisuals)
--*       同一事件; 原版 LastStand/TutorialSetup 有 Lua 订阅先例, 无需任何面板
--* 投影: IsoUtils.XToScreen/YToScreen + getZoom/相机偏移/瓦片高度修正,
--*       与 Java 侧 ZombieUtils.getScreenPositionX/Y 完全同一套公式
--* 性能: 关闭或无结果时早退; 半径内未超限时按原序绘制，超限时只保留最近的 worldMaxMarkers。
--* 留痕: 纯客户端渲染, 零网络包零日志
--*********************************************************
EtherItemSearch.worldDrawRadius = 150; -- 仅世界显示半径；扫描结果不按显示条数截断
EtherItemSearch.worldMaxMarkers = 60;  -- 单帧最多绘制条数, 命中洪峰时取最近的
EtherItemSearch._worldProbe = nil;     -- nil=未探测; true=投影可用; false=投影原语不可达(自动禁用, 不影响其它功能)

local scratchD2 = {};
local scratchP = {};

local function siftMarkerDown(index, size, d2, point)
    local child = index * 2;
    while child <= size do
        local childD2 = scratchD2[child];
        if child < size and scratchD2[child + 1] > childD2 then
            child = child + 1;
            childD2 = scratchD2[child];
        end
        if d2 >= childD2 then break end
        scratchD2[index], scratchP[index] = childD2, scratchP[child];
        index = child;
        child = index * 2;
    end
    scratchD2[index], scratchP[index] = d2, point;
end

local function worldProbeOk()
    if EtherItemSearch._worldProbe ~= nil then return EtherItemSearch._worldProbe end
    local ok = pcall(function()
        IsoUtils.XToScreen(0.5, 0.5, 0, 0);
        IsoUtils.YToScreen(0.5, 0.5, 0, 0);
        IsoCamera.getOffX();
        IsoCamera.getOffY();
        getCore():getZoom(0);
        Core.getTileScale();
        getCore():getScreenWidth();
        getCore():getScreenHeight();
        local tm = getTextManager();
        tm:MeasureStringX(UIFont.Small, "0");
        -- 8 参无缩放形式 (原版 DebugDemoTime 同款), 不赌 9 参重载的 Kahlua 分派
        tm:DrawString(UIFont.Small, 0, 0, "0", 0, 0, 0, 0);
        etherDrawThinLine(0, 0, 0, 0, 0, 0, 0, 0);  -- Java 暴露的画线原语 (RenderingAPI, 雷达线)
    end);
    EtherItemSearch._worldProbe = ok;
    if not ok then
        print("[modcore] 世界标记: 投影/绘制原语不可用, 功能自动禁用 (其余功能不受影响)");
    end
    return ok;
end

local function worldToScreen(x, y, z, wallOffset)
    -- 玩家索引恒 0: IsoCamera.frameState.playerIndex 是 Java 公开字段, Kahlua 只暴露
    -- 方法不暴露字段 (实测 "attempted index: playerIndex of non-table"); 单人/多人客户端
    -- 该索引均为 0, 仅分屏非 0 (本 mod 不支持分屏)
    -- wallOffset: 竖直锚定偏移 —— 人物站立用半墙高 128/(2/tileScale) (胸口锚定,
    -- 与 Java 侧 ZombieUtils 一致); 物品贴地传 0 (否则线终点/标签整体高出约半格,
    -- 即实机"追踪线指向过高")
    local sx = IsoUtils.XToScreen(x, y, z, 0);
    local sy = IsoUtils.YToScreen(x, y, z, 0);
    local zoom = getCore():getZoom(0);
    sx = (sx - IsoCamera.getOffX()) / zoom;
    sy = (sy - IsoCamera.getOffY() - wallOffset) / zoom;
    return sx, sy;
end

local function drawWorldMarkers()
    if not EtherItemSearch.isWorldEnabled() then return end
    local furniture = EtherItemSearch.mode == "furniture";
    local results = EtherItemSearch.results;
    -- 注意: PZ 的 Kahlua 环境没有裸 next(), 只有 pairs/ipairs —— 用 # 判空
    if results == nil or #results == 0 then return end
    local player = getPlayer();
    if player == nil then return end
    if not worldProbeOk() then return end

    EtherItemSearch.refreshFloorLabels(); -- two template reads per frame, none per marker
    local px, py, pz = player:getX(), player:getY(), player:getZ();
    -- 人物屏幕锚点: 雷达线起点 (半墙高胸口锚定 + 头顶 60, 与 Java 侧载具/僵尸雷达同款)
    local psx, psy = worldToScreen(px, py, pz, 128 / (2 / Core.getTileScale()));
    local r2max = EtherItemSearch.worldDrawRadius * EtherItemSearch.worldDrawRadius;
    local maxN = EtherItemSearch.worldMaxMarkers;

    local cnt = 0;
    local heapReady = false;
    for _, p in pairs(results) do
        local dx, dy = p.x + 0.5 - px, p.y + 0.5 - py;
        local d2 = dx * dx + dy * dy;
        if d2 <= r2max then
            if cnt < maxN then
                cnt = cnt + 1;
                scratchD2[cnt], scratchP[cnt] = d2, p;
            else
                -- Build the heap only on overflow so sparse draws keep their original order.
                if not heapReady then
                    heapReady = true;
                    for i = math.floor(cnt / 2), 1, -1 do
                        siftMarkerDown(i, cnt, scratchD2[i], scratchP[i]);
                    end
                end
                if d2 < scratchD2[1] then siftMarkerDown(1, cnt, d2, p); end
            end
        end
    end
    if cnt == 0 then return end

    if heapReady then
        for i = cnt, 2, -1 do
            local d2, point = scratchD2[i], scratchP[i];
            scratchD2[i], scratchP[i] = scratchD2[1], scratchP[1];
            siftMarkerDown(1, i - 1, d2, point);
        end
    end

    local tm = getTextManager();
    local sw, sh = getCore():getScreenWidth(), getCore():getScreenHeight();
    -- 载具模式: 配色跟随 ESP 载具色 (用户在设置页可调), 标签取车名不取数量
    local vehicle = EtherItemSearch.mode == "vehicles";
    local cr, cg, cb = 1, 0.78, 0.35;
    if vehicle and type(getVehicleUIColor) == "function" then
        local c = getVehicleUIColor();
        if c ~= nil then cr, cg, cb = c:getR(), c:getG(), c:getB(); end
    end
    -- 车辆坐标是实车位置, 不加物品用的格心 +0.5; 竖直锚定用半墙高让标签落在车身而非地面
    local off = vehicle and 0 or 0.5;
    local wall = vehicle and 128 / (2 / Core.getTileScale()) or 0;
    for i = 1, cnt do
        local p = scratchP[i];
        local sx, sy = worldToScreen(p.x + off, p.y + off, p.z or 0, wall);
        -- 雷达线: 物品 → 人物头顶 (+60 垂直偏移), 与载具/僵尸雷达同款 —— 视野外也画
        -- (投影坐标由 GPU 裁剪, 但线的方向可见, 可指引屏幕外物品方位)
        etherDrawThinLine(sx, sy, psx, psy + 60, cr, cg, cb, 0.8);

        if sx > -160 and sy > -20 and sx < sw and sy < sh then
            -- 物品侧文字: 名称 x数量 + 绝对楼层，换玩家楼层不改变目标层名
            -- 数量分隔用 ASCII x: 游戏 Small 字体缺 × 字形, 实测渲染成空白 (实机截图 "扳手 1")
            -- 文字主体预拼于扫描完成时 (cur.out 侧 label 字段), 此处只拼楼层小尾巴
            local floorTag = " " .. EtherItemSearch.floorLabel(p.z or 0);
            local text = ((furniture or vehicle) and p.name or p.label or (p.name .. " x" .. p.count)) .. floorTag;
            local tx = sx - tm:MeasureStringX(UIFont.Small, text) / 2;
            -- 阴影 + 主字双层, 与 ESP 文字同款画法; 琥珀色区别于僵尸红/载具白
            -- DrawString 用 8 参无缩放形式 (原版先例), 不赌 9 参重载分派
            tm:DrawString(UIFont.Small, tx + 1, sy + 1, text, 0, 0, 0, 0.9);
            tm:DrawString(UIFont.Small, tx, sy, text, cr, cg, cb, 1);
        end

        if not furniture then
            local dist = math.floor(math.sqrt(scratchD2[i]));
            local dc = math.max(30, math.min(150, dist));
            local ddx, ddy = sx - psx, sy - (psy + 60);
            local dlen = math.sqrt(ddx * ddx + ddy * ddy);
            if dlen > 1 then
                local ratio = dc / dlen;
                local nx = psx + ratio * ddx;
                local ny = (psy + 60) + ratio * ddy;
                local dtext = tostring(dist);
                local ntx = nx - tm:MeasureStringX(UIFont.Small, dtext) / 2;
                tm:DrawString(UIFont.Small, ntx + 1, ny + 1, dtext, 0, 0, 0, 0.9);
                tm:DrawString(UIFont.Small, ntx, ny, dtext, cr, cg, cb, 1);
            end
        end
    end
    for i = 1, cnt do scratchD2[i] = nil; scratchP[i] = nil; end
end

if Events ~= nil then
    handlers.OnPostUIDraw = drawWorldMarkers;
    Events.OnPostUIDraw.Remove(drawWorldMarkers);
    Events.OnPostUIDraw.Add(drawWorldMarkers);
end
