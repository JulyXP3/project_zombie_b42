--*********************************************************
--* AutoDriveMap: 伪·自动驾驶地图锚定 (研判 §五「地图联动」)
--*
--* 三处挂钩 (EtherDriveModule 同款防御式, 类不存在时自动跳过):
--*   1. 自有 UIMap (主构建 minimap): 重定义 onRightMouseUp — 传送选项统一走
--*      addTeleportOptions (2026-09-15 九十八: 车内=汽车传送/车外=步行两档)
--*      + 追加「伪 · 自动驾驶至此」并列选项 (锚定不限区块有效性: 终点可以是
--*      未探索区, 与滚动规划衔接);
--*   2. 原版 M 大地图 ISWorldMap: 包装 onRightMouseUp — 普通玩家原版直接
--*      return false 无任何菜单 (实测 M 地图没选项的根因), 我们补出自有菜单;
--*      admin/调试菜单已弹出时把锚定追加进同一菜单;
--*   3. 原版 ISMap (背包地图物品阅读界面): 原版未定义 onRightMouseUp, 直接定义。
--* 终点标记: 两图 render 后追加绘制 (worldToUI 换算, 视口内才画)。
--*
--* 锚定语义 (§五): AutoDriveAPI.autoDriveTarget(x, y) — z=0 车辆贴地,
--* 到达半径 4 格; 再锚定 = 换终点并重规划; 行驶中锚定 = 直接改道, 无需先停。
--* 开图与驾驶并存: M 地图是 UI 覆盖层不暂停 MP, 可边开边改终点。
--*********************************************************

require "ISUI/ISPanel"

if AutoDriveMap ~= nil then
    for _, hook in ipairs(AutoDriveMap.hooks) do
        if hook.class[hook.key] == hook.installed then
            hook.class[hook.key] = hook.previous;
        end
    end
end
AutoDriveMap = { hooks = {} };
local function rememberHooks(class)
    if class == nil then return; end
    for _, key in ipairs({ "onRightMouseUp", "onAutoDriveAnchor", "render" }) do
        table.insert(AutoDriveMap.hooks, { class = class, key = key, previous = rawget(class, key) });
    end
end
rememberHooks(UIMap);
rememberHooks(ISWorldMap);
rememberHooks(ISMap);

--*********************************************************
--* 地图动作的即时反馈 (四百八十八): 统一走人物头顶浮字, 不再用 player:Say。
--* 原因: Say 会写聊天栏 (ChatManager.showInfoMessage) 且带用户名, 与导航期间
--* "状态变化走头顶"的口径冲突; 同一次锚定会同时冒出聊天气泡 + 头顶浮字两条。
--* 复用 AutoDriveController 的提示队列 (autoDrivePollNotice), 由 EtherDriveModule
--* 的节流轮询统一出字, 这里只负责把"本地动作"也塞进同一条通道。
--*********************************************************
local function pushLocalNotice(key, isError)
    if type(autoDriveNotice) == "function" then
        autoDriveNotice(key, isError and 1 or 0);
    end
end

--*********************************************************
--* 锚定动作: 调 API, 成功/失败都在头顶给一条 (状态行见驾驶页)
--*********************************************************
local function anchorDriveTarget(worldX, worldY)
    if type(autoDriveTarget) ~= "function" then return; end
    local player = getPlayer();
    if player == nil then return; end
    if autoDriveTarget(worldX, worldY) then
        pushLocalNotice("UI_Drive_MapAnchored", false);
    else
        local msgKey = autoDriveGetMessage();
        pushLocalNotice(msgKey ~= nil and msgKey ~= "" and msgKey or "UI_DrivePanel_MsgNoVehicle", true);
    end
end

--*********************************************************
--* 清除导航线动作: 接管/到达后路线保留显示, 改道别处时显式清掉
--*********************************************************
local function clearDriveRoute()
    if type(autoDriveClearRoute) ~= "function" then return; end
    local player = getPlayer();
    if player == nil then return; end
    if autoDriveClearRoute() then
        pushLocalNotice("UI_Drive_MapCleared", false);
    end
end

--*********************************************************
--* 继续导航动作: 接管后沿保留的原路线/原终点恢复自动驾驶 (所见即所行)
--*********************************************************
local function resumeDriveRoute()
    if type(autoDriveResume) ~= "function" then return; end
    local player = getPlayer();
    if player == nil then return; end
    if autoDriveResume() then
        pushLocalNotice("UI_Drive_MapResumed", false);
    else
        local msgKey = autoDriveGetMessage();
        pushLocalNotice(msgKey ~= nil and msgKey ~= "" and msgKey or "UI_DrivePanel_MsgNoVehicle", true);
    end
end

-- IDLE 且有保留路线时加「继续导航 / 清除导航线」两项 (自动驾驶进行中都不显示)
local function addResumeAndClearOptions(context)
    if type(autoDriveGetRouteCount) ~= "function" or autoDriveGetRouteCount() < 1 then return; end
    if type(autoDriveIsActive) == "function" and autoDriveIsActive() then return; end
    context:addOption(tr("UI_Drive_MapResume"), nil, resumeDriveRoute);
    context:addOption(tr("UI_Drive_MapClearRoute"), nil, clearDriveRoute);
end

--*********************************************************
--* 导航路线画线: 路点连线 + 终点标记 (render 包装共用)。
--* 路线 = 大地图同源道路矢量 (Java RoadNetwork), 蓝色实心线严格贴地图大路;
--* 路点同一个 UI 周期只读一次, 每图独立投影后批量裁剪线段。
--* 路线来源、终点与驾驶算法不改, 不再按每两像素逐块跨界绘制。
--*********************************************************
local function drawDriveRoute(self)
    if self.mapAPI == nil or type(mapDrawSegments) ~= "function" then return; end
    local route = MapData.currentRoute();
    if route.count < 2 then return; end
    local r, g, b = 1.0, 0.6, 0.2;
    if route.kind == "road" or route.kind == "roadwm" then r, g, b = 0.35, 0.55, 1.0; end
    local segments = self.mapRouteSegments or {};
    self.mapRouteSegments = segments;
    local ux0, uy0, index = nil, nil, 1;
    for i = 1, route.count * 2, 2 do
        local wx, wy = route.points[i], route.points[i + 1];
        local ux, uy = self.mapAPI:worldToUIX(wx, wy), self.mapAPI:worldToUIY(wx, wy);
        if ux0 ~= nil then
            segments[index], segments[index + 1], segments[index + 2], segments[index + 3] = ux0, uy0, ux, uy;
            index = index + 4;
        end
        ux0, uy0 = ux, uy;
    end
    for i = index, #segments do segments[i] = nil; end
    mapDrawSegments(segments, route.count - 1, self:getAbsoluteX(), self:getAbsoluteY(),
        self:getWidth(), self:getHeight(), r, g, b, 1.0);
end

--*********************************************************
--* 终点标记绘制 (render 包装共用): 脉动十字标 + 文案, 视口内才画。
--* 门控 = 路线存在 (而非 isActive): 手动接管/到达后导航线与终点标记
--* 保留显示, 直到下次锚定换目标 (2026-09-07 用户需求"我需要导航线")。
--*********************************************************
local function drawDriveMarkerContents(self)
    drawDriveRoute(self);
    local tx, ty = autoDriveGetTargetX(), autoDriveGetTargetY();
    local ux = self.mapAPI:worldToUIX(tx, ty);
    local uy = self.mapAPI:worldToUIY(tx, ty);
    -- 视口剔除 (不裁剪的话会画出地图容器外)
    if ux < 0 or uy < 0 or ux > self:getWidth() or uy > self:getHeight() then return; end
    local s = 5;
    local r, g, b, a = 1.0, 0.35, 0.25, 1.0;
    -- 十字标
    self:drawRect(ux - s * 2, uy - 1, s * 4, 2, a, r, g, b);
    self:drawRect(ux - 1, uy - s * 2, 2, s * 4, a, r, g, b);
    self:drawRectBorder(ux - s, uy - s, s * 2, s * 2, 1, r, g, b);
    self:drawText(tr("UI_Drive_MapTarget"), ux + 8, uy - 4, r, g, b, a, UIFont.Small);
end

local function drawDriveMarker(self)
    if type(autoDriveGetRouteCount) ~= "function" or autoDriveGetRouteCount() < 1
        or self.mapAPI == nil then return; end
    self:suspendStencil();
    self:clampStencilRectToParent(0, 0, self:getWidth(), self:getHeight());
    local ok, err = pcall(drawDriveMarkerContents, self);
    self:clearStencilRect();
    self:resumeStencil();
    if not ok then error(err); end
end

--*********************************************************
--* 传送选项统一入口 (2026-09-15 九十八 修复): 三处地图菜单 (自有 UIMap / 原版 M 大地图
--* ISWorldMap / 背包地图 ISMap) 都走这里 —— 车内 = 「汽车传送」独立项 (乘客可见, 点了被
--* 明确拒绝), 车外 = 步行两档; 区块无效则不加传送项 (锚定项不受此限)。
--* 事故背景: 本文件整体替换 UIMap.onRightMouseUp (九十六的「汽车传送」只加在 UIMap 侧,
--* 被吞掉), 且 M 地图包装从未接传送项 → 用户 MP 实测: 面板/minimap 只有步行两档、
--* M 大地图只有锚定项。传送方法统一挂 UIMap 类表 (方法自会用 getPlayer() 兜底)。
--*********************************************************
local addTeleportOptions = MapActions.addTeleportOptions;

--*********************************************************
--* 挂钩 1: 自有 UIMap。防御式: UIMap 不存在时整体跳过。
--*********************************************************
if UIMap ~= nil and UIMap.onRightMouseUp ~= nil then
    -- 重定义 onRightMouseUp: 原体保留 (传送选项), 追加锚定选项。
    -- (不 wrap 复调: 原实现内部自建 ISContextMenu, 二次 get 会叠出第二个菜单)
    -- ⚠ 本函数**整体替换** UIMap.onRightMouseUp 且本模块加载在后 (才是实际生效的菜单),
    --   UIMap 侧新增右键选项必须在此同步 —— 2026-09-14 教训: 「快速移动(穿墙)」只加在
    --   UIMap 侧, 被本替换吞掉 (用户实测右键缺失)。传送统一走 addTeleportOptions。
    function UIMap:onRightMouseUp(x, y)
        local context = ISContextMenu.get(0, x + self:getAbsoluteX(), y + self:getAbsoluteY());
        local worldX = self.mapAPI:uiToWorldX(x, y);
        local worldY = self.mapAPI:uiToWorldY(x, y);
        addTeleportOptions(context, worldX, worldY);
        -- 自动驾驶锚定: 不做 isValidChunk 门禁 — 终点允许落在未探索区 (滚动规划衔接)
        context:addOption(tr("UI_Drive_MapAnchor"), self, self.onAutoDriveAnchor, worldX, worldY);
        addResumeAndClearOptions(context);
        return true;
    end

    function UIMap:onAutoDriveAnchor(worldX, worldY)
        anchorDriveTarget(worldX, worldY);
    end

    -- 终点标记: 原 render 后追加
    local _origUIMapRender = UIMap.render;
    function UIMap:render()
        _origUIMapRender(self);
        drawDriveMarker(self);
    end
end

--*********************************************************
--* 挂钩 2: 原版 M 大地图 ISWorldMap (按 M 打开的世界地图; 注意不是 ISMap —
--* 那是背包地图物品的阅读界面, 见挂钩 3)。原版 onRightMouseUp 三种走向:
--*   symbolsUI 消费 → true; admin/调试 → 自建菜单 (网格/传送等) → true;
--*   普通玩家 → 直接 return false (原版永远无菜单, 这是 M 地图没选项的根因)。
--* 包装: 别人已弹菜单时把锚定追加进已开菜单 — ISContextMenu.get 是
--* "清空+复用"单例, 不能二次 get (会清掉别人的选项); 未弹时自建仅有锚定的菜单。
--*
--* 「已弹菜单」判定 = 可见性 + 本次点击坐标匹配 (requestX/requestY 由
--* ISContextMenu.get 写入), 不能只看返回值 — DebugMenu 系 mod 把原版调用
--* 注释掉并 return nil, 仅靠返回值会误判"没人弹" → 二次 get clear() 掉它刚
--* 弹的菜单, 其「传送」选项被清掉 (2026-09-11 实测: SP 下 DebugMenu 地图传送
--* 消失的根因; 该 mod 挂钩有 isAdmin 门禁, SP 恒通过 → 只在 SP/MP-admin 出现)。
--*********************************************************
if ISWorldMap ~= nil then
    local _origWorldMapRightUp = ISWorldMap.onRightMouseUp;
    function ISWorldMap:onRightMouseUp(x, y)
        local consumed = false;
        if _origWorldMapRightUp ~= nil then
            consumed = (_origWorldMapRightUp(self, x, y) and true) or false;
        end
        if self.mapAPI == nil or type(autoDriveTarget) ~= "function" or getPlayer() == nil then
            return consumed;
        end
        local ax = x + self:getAbsoluteX();
        local ay = y + self:getAbsoluteY();
        local worldX = self.mapAPI:uiToWorldX(x, y);
        local worldY = self.mapAPI:uiToWorldY(x, y);
        local ctx = getPlayerContextMenu(0);
        local menuFresh = ctx ~= nil and ctx.addOption ~= nil and ctx:isVisible()
                and ctx.requestX == ax and ctx.requestY == ay;
        if menuFresh then
            -- 已开菜单 (vanilla admin / DebugMenu 系): 追加, 绝不二次 get (清空)
            addTeleportOptions(ctx, worldX, worldY);
            ctx:addOption(tr("UI_Drive_MapAnchor"), self, self.onAutoDriveAnchor, worldX, worldY);
            addResumeAndClearOptions(ctx);
            return true;
        end
        if consumed then
            return true;   -- symbolsUI 编辑态消费 (无菜单) — 不另开
        end
        local context = ISContextMenu.get(0, ax, ay);
        addTeleportOptions(context, worldX, worldY);
        context:addOption(tr("UI_Drive_MapAnchor"), self, self.onAutoDriveAnchor, worldX, worldY);
        addResumeAndClearOptions(context);
        return true;
    end

    function ISWorldMap:onAutoDriveAnchor(worldX, worldY)
        anchorDriveTarget(worldX, worldY);
    end

    -- 终点标记: 原 render 后追加 (mapAPI v3 同样有 uiToWorldX/worldToUIX)
    if ISWorldMap.render ~= nil then
        local _origWorldMapRender = ISWorldMap.render;
        function ISWorldMap:render()
            _origWorldMapRender(self);
            drawDriveMarker(self);
        end
    end
end

--*********************************************************
--* 挂钩 3: ISMap (背包地图物品阅读界面)。B42 ISMap 无 onRightMouseUp 定义
--* (基类返回 false), 直接定义即可; 若未来原版加了实现则退化为包装。
--* 同挂钩 2 加固: 别人 (包装前) 已弹菜单 → 追加不二次 get。
--*********************************************************
if ISMap ~= nil then
    local _origISMapRightUp = ISMap.onRightMouseUp;
    function ISMap:onRightMouseUp(x, y)
        if _origISMapRightUp ~= nil then
            _origISMapRightUp(self, x, y);
        end
        if self.mapAPI == nil or type(autoDriveTarget) ~= "function" then
            return;
        end
        local ax = x + self:getAbsoluteX();
        local ay = y + self:getAbsoluteY();
        local worldX = self.mapAPI:uiToWorldX(x, y);
        local worldY = self.mapAPI:uiToWorldY(x, y);
        local ctx = getPlayerContextMenu(0);
        if ctx ~= nil and ctx.addOption ~= nil and ctx:isVisible()
                and ctx.requestX == ax and ctx.requestY == ay then
            addTeleportOptions(ctx, worldX, worldY);
            ctx:addOption(tr("UI_Drive_MapAnchor"), self, self.onAutoDriveAnchor, worldX, worldY);
            addResumeAndClearOptions(ctx);
            return;
        end
        local context = ISContextMenu.get(0, ax, ay);
        addTeleportOptions(context, worldX, worldY);
        context:addOption(tr("UI_Drive_MapAnchor"), self, self.onAutoDriveAnchor, worldX, worldY);
        addResumeAndClearOptions(context);
    end

    function ISMap:onAutoDriveAnchor(worldX, worldY)
        anchorDriveTarget(worldX, worldY);
    end

    -- 终点标记: 原 render 后追加 (ISMap.render 有原版实现)
    if ISMap.render ~= nil then
        local _origISMapRender = ISMap.render;
        function ISMap:render()
            _origISMapRender(self);
            drawDriveMarker(self);
        end
    end
end

for _, hook in ipairs(AutoDriveMap.hooks) do
    hook.installed = hook.class[hook.key];
end
