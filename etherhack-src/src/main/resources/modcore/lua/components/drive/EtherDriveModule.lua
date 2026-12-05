require "ISUI/ISPanel"

--*********************************************************
--* EtherDriveModule: 导航模式模块盒 (载具页内 — EtherVehiclePanel.build
--* 末尾经全局 EtherDriveModule_addTo(panel) 追加; 用户定夺 2026-09-05:
--* 放「载具」页不设独立驾驶 Tab, 研判 §八 UI 设计同步修正;
--* 2026-09-06 更名「导航模式」— 沿道路网开往终点, 用户拍板)
--*
--* 盒内内容 (研判 §五):
--*   1. 状态行 (动态): 状态机状态 + 目标坐标 / 最近消息 / 服务端限速→硬顶
--*      (消息行与状态行同文时自动隐藏 — 驾驶中不再重复显示);
--*   2. 巡航速度输入行: [0] = 自适应 (默认, 取硬顶 = 服务端限速×0.95 与车辆极速
--*      的较小者, 一百八十七 起不再压 55 从容档), 正值 = 指定目标速
--*      (仍被硬顶钳制); 应用/重置 (0 = 系统自己定, 用户对速度的全部控制权);
--*   3. 说明行: M 地图右键锚定出发 + 任意驾驶键当帧接管。
--* 停止按钮已移除 (2026-09-06 用户拍板): 按任意驾驶键即当帧接管 = 停止,
--* 到达/下车/引擎熄火自动结束, 无需独立按钮。
--*
--* 蠕行脱困 (研判 §六 可选扩展, 默认关+需实测) v1 不入库: 冻结态下物理整个停用,
--* 其实现属传送类盲采步进通道, 待实测后单列开关。
--*
--* 依赖: EtherTheme / EtherFormPanel / UICheckbox / UIButton (modcoreMenu
--* 模块清单先于载具页构建加载)。
--* Java 暴露面: autoDrive* 全局函数 (AutoDriveAPI)。
--*********************************************************

--*********************************************************
--* 动态状态行 (每帧渲染拉取, Java 调用量 3 次/帧, 与其他面板 render 惯例一致)
--*********************************************************
local StatusRow = ISPanel:derive("EtherDriveStatus");

local STATE_KEYS = {
    [0] = "UI_DrivePanel_StatusIdle",
    [1] = "UI_DrivePanel_StatusDriving",
    [2] = "UI_DrivePanel_StatusBrakeToBoundary",
    [3] = "UI_DrivePanel_StatusWaitLoad",
    [4] = "UI_DrivePanel_StatusIdle",
};

-- 二百七十七 (L6): 行 1/行 3 按源值记忆化 — 状态/目标/限速没变就复用上帧串
-- (原每帧两次 tr 模板 + format ×3 + 拼接 + 颜色表分配)
local STATUS_LINE_COLOR = { r = 1, g = 1, b = 1, a = 1 };
-- lang 必须进键: 模块级缓存跨面板重建存活, 语言按钮重建 EtherMain 不会清它;
-- 旧实现只按状态/限速判断 → 在 RU 下渲染过一次后, 切 CN/EN 仍复用俄文串。
local statusCache = { s = nil, act = nil, tx = nil, ty = nil, line1 = nil, lim = nil, cap = nil, line3 = nil, lang = nil };

function StatusRow:render()
    local y = 0;
    local lang = getLanguage();
    -- 行 1: 状态 + 目标坐标
    local stateId = autoDriveGetStateId();
    local act = autoDriveIsActive();
    local tx = act and autoDriveGetTargetX() or nil;
    local ty = act and autoDriveGetTargetY() or nil;
    local c = statusCache;
    if c.lang ~= lang or c.s ~= stateId or c.act ~= act or c.tx ~= tx or c.ty ~= ty then
        local line = tr("UI_DrivePanel_Status") .. ": " .. tr(STATE_KEYS[stateId] or "UI_DrivePanel_StatusIdle");
        if act then
            line = line .. string.format("  (%d, %d)", tx, ty);
        end
        c.s, c.act, c.tx, c.ty, c.line1 = stateId, act, tx, ty, line;
    end
    EtherTheme.drawHintText(self, c.line1, 0, y, STATUS_LINE_COLOR, 1);
    y = y + EtherTheme.fontHgtHint;
    -- 行 2: 最近消息 (锚定结果/取消原因/到达提示); 与状态行同文时隐藏
    -- (驾驶中消息恒为状态键, 原样渲染 = 与行 1 重复 — 实测冗余, 用户拍板去除)
    local msgKey = autoDriveGetMessage();
    if msgKey ~= nil and msgKey ~= "" and msgKey ~= (STATE_KEYS[stateId] or "") then
        EtherTheme.drawHintText(self, tr(msgKey), 0, y, EtherTheme.textDim, 1);
        y = y + EtherTheme.fontHgtHint;
    end
    -- 行 3: 速度体系提示 (服务端限速 → 硬顶, 登录同步可读, 研判 §四.3)
    local limit = autoDriveGetSpeedLimit();
    local cap = autoDriveGetHardCap();
    if c.lang ~= lang or c.lim ~= limit or c.cap ~= cap then
        c.lim, c.cap = limit, cap;
        c.line3 = tr("UI_DrivePanel_HintLimit", { limit = string.format("%.0f", limit), cap = string.format("%.0f", cap) });
    end
    c.lang = lang;   -- 两行都判断完再落语言, 语言变化时行 1/行 3 同帧重算
    EtherTheme.drawHintText(self, c.line3, 0, y, EtherTheme.textDim, 1);
end

StatusRow.onMouseDown = UIRowBox.onMouseDown;
StatusRow.onMouseUp = UIRowBox.onMouseUp;
StatusRow.onMouseMove = UIRowBox.onMouseMove;

function StatusRow:new(x, y, w, h)
    local o = ISPanel:new(x, y, w, h);
    setmetatable(o, self);
    self.__index = self;
    o.background = false;
    o.backgroundColor = { r = 0, g = 0, b = 0, a = 0 };
    o.borderColor = { r = 0, g = 0, b = 0, a = 0 };
    o.moveWithMouse = false;
    return o;
end

--*********************************************************
--* 静态说明行 (EtherCharacterPanel 的 ModuleHint 同款, 折行构造时算一次)
--*********************************************************
local HintRow = ISPanel:derive("EtherDriveHint");

function HintRow:render()
    for i = 1, #self.lines do
        EtherTheme.drawHintText(self, self.lines[i], 0, (i - 1) * EtherTheme.fontHgtHint,
            EtherTheme.textDim, 0.9);
    end
end

HintRow.onMouseDown = UIRowBox.onMouseDown;
HintRow.onMouseUp = UIRowBox.onMouseUp;
HintRow.onMouseMove = UIRowBox.onMouseMove;

function HintRow:new(x, y, w, text)
    local lines = EtherTheme.wrapHint(text, w - 8);
    local o = ISPanel:new(x, y, w, #lines * EtherTheme.fontHgtHint + 2);
    setmetatable(o, self);
    self.__index = self;
    o.background = false;
    o.backgroundColor = { r = 0, g = 0, b = 0, a = 0 };
    o.borderColor = { r = 0, g = 0, b = 0, a = 0 };
    o.moveWithMouse = false;
    o.lines = lines;
    return o;
end

--*********************************************************
--* 巡航速度输入行 (EtherCharacterPanel placeEntryRow 同款: 标签 + 输入框 +
--* 应用/重置, 紧贴排版, 放不下时标签独占一行)。返回占用高度。
--*********************************************************
local function cruiseEntryRowHeight(innerW)
    local tm = getTextManager();
    local title = tr("UI_DrivePanel_CruiseSpeed");
    local btnW = UIButton.measureGroupWidth({
        tr("UI_CharacterPanel_ApplyButton"), tr("UI_CharacterPanel_ResetButton") });
    local ctrlW = EtherFormPanel.ENTRY_W + (EtherTheme.ctrlGap + btnW) * 2;
    if tm:MeasureStringX(UIFont.Small, title) + EtherTheme.ctrlGap + ctrlW > innerW then
        return EtherTheme.fontHgtSmall + 4 + EtherTheme.entryH;
    end
    return math.max(EtherTheme.entryH, EtherTheme.ctrlH);
end

local function placeCruiseEntryRow(panel, bx, by, innerW)
    local tm = getTextManager();
    local title = tr("UI_DrivePanel_CruiseSpeed");
    local gap = EtherTheme.ctrlGap;
    local btnW = UIButton.measureGroupWidth({
        tr("UI_CharacterPanel_ApplyButton"), tr("UI_CharacterPanel_ResetButton") });
    local ctrlW = EtherFormPanel.ENTRY_W + (gap + btnW) * 2;
    local labelW = tm:MeasureStringX(UIFont.Small, title);
    local twoLine = labelW + gap + ctrlW > innerW;

    local rowH = EtherTheme.entryH;
    local ctrlY = twoLine and (by + EtherTheme.fontHgtSmall + 4) or by;
    local labelRowH = twoLine and EtherTheme.fontHgtSmall or rowH;
    local label = EtherTheme.makeLabel(bx, by, labelRowH, title);
    panel:addChild(label);

    local cx = twoLine and bx or (bx + labelW + gap);
    local entryW = math.min(EtherFormPanel.ENTRY_W, bx + innerW - cx);

    local entry = ISTextEntryBox:new(tostring(autoDriveGetCruiseSpeed()), cx, ctrlY, entryW, rowH);
    EtherTheme.styleEntry(entry);
    entry:initialise();
    entry:instantiate();

    local function applyEntry()
        local num = tonumber(entry:getText());
        if num ~= nil then
            if num < 0 then num = 0; end
            if num > 200 then num = 200; end
            autoDriveSetCruiseSpeed(num);
        end
    end
    entry.onTextChange = applyEntry;
    panel:addWidget(entry);

    local bx2 = cx + entryW + gap;
    local applyBtn = UIButton:new(bx2, ctrlY + EtherTheme.entryBtnDY, btnW,
        EtherTheme.ctrlH, tr("UI_CharacterPanel_ApplyButton"), applyEntry, btnW);
    applyBtn:initialise();
    applyBtn:instantiate();
    panel:addChild(applyBtn);

    local resetBtn = UIButton:new(bx2 + btnW + gap, ctrlY + EtherTheme.entryBtnDY, btnW,
        EtherTheme.ctrlH, tr("UI_CharacterPanel_ResetButton"), function()
            entry:setText("0");
            applyEntry();
        end, btnW);
    resetBtn:initialise();
    resetBtn:instantiate();
    panel:addChild(resetBtn);

    if twoLine then
        return EtherTheme.fontHgtSmall + 4 + rowH;
    end
    return math.max(rowH, EtherTheme.ctrlH);
end

--*********************************************************
--* 追加进宿主页 (EtherVehiclePanel): addModule 同族模块盒。
--* 高度预算与摆放同一套判定 (与载具页既有模块同构)。
--*********************************************************
--* 车辆重置结果 → 提示文案 (三百三十): 后端返回结果码, 面板不再"点了没反应"。
local RESET_KEYS = {
    ["checking"] = "UI_DrivePanel_ResetChecking",
    ["cancelled"] = "UI_DrivePanel_ResetCancelled",
    ["busy"] = "UI_DrivePanel_ResetBusy",
    ["lifted"] = "UI_DrivePanel_ResetLifted",
    ["uprighted"] = "UI_DrivePanel_ResetUprighted",
    ["dropped"] = "UI_DrivePanel_ResetDropped",
    ["blocked-chunks"] = "UI_DrivePanel_ResetBlocked",
    ["chunk-ring-not-loaded"] = "UI_DrivePanel_ResetBlocked",
    ["no-vehicle"] = "UI_DrivePanel_ResetNoVehicle",
    ["no vehicle"] = "UI_DrivePanel_ResetNoVehicle",
    ["no-driver"] = "UI_DrivePanel_ResetNoVehicle",
    ["noop"] = "UI_DrivePanel_ResetNoop",
};
local resetWatching = false;
local resetNextMs = 0;
local function resetFeedback(result)
    local key = RESET_KEYS[result] or "UI_DrivePanel_ResetFailed";
    local isError = not (result == "checking" or result == "cancelled"
        or result == "lifted" or result == "uprighted" or result == "dropped" or result == "noop");
    local player = getPlayer();
    if HaloTextHelper ~= nil and player ~= nil then
        local color = isError and HaloTextHelper.getColorRed() or HaloTextHelper.getColorGreen();
        HaloTextHelper.addText(player, tr(key), "[col=175,175,175], [/]", color);
    end
end

local function resetVehicle()
    local ok = autoDriveResetVehicle();
    local result = ok and "checking" or "error";
    if type(autoDriveGetResetResult) == "function" then
        local okr, v = pcall(autoDriveGetResetResult);
        if okr and type(v) == "string" then result = v; end
    end
    resetWatching = result == "checking";
    resetNextMs = 0;
    resetFeedback(result);
end

-- 只在本次按钮操作尚未结束时读状态，实际落地观察仍由 Java 既有 OnTick 推进。
Events.OnTick.Add(function()
    if not resetWatching then return; end
    local now = getTimestampMs();
    if now < resetNextMs then return; end
    resetNextMs = now + 100;
    local ok, result = pcall(autoDriveGetResetResult);
    if not ok then result = "error"; end
    if result ~= "checking" then
        resetWatching = false;
        resetFeedback(result);
    end
end);

function EtherDriveModule_addTo(panel)
    local w = panel:_rowContentW();
    local innerW = w - EtherFormPanel.BOX_PAD_X * 2;

    -- 高度预算 (与摆放同一套判定)
    local statusH = 3 * EtherTheme.fontHgtHint + 4;
    local entryH = cruiseEntryRowHeight(innerW);
    local resetBtnW = UIButton.measureGroupWidth({ tr("UI_DrivePanel_ResetVehicle") });
    local resetH = EtherTheme.ctrlH;
    -- ②.6 诊断日志行 (排障用, 内部模式: 无文字说明, 仅开关)
    local diagRowH = math.max(18, EtherTheme.fontHgtSmall + 4);
    local hintH = #EtherTheme.wrapHint(tr("UI_DrivePanel_Hint"), innerW - 8) * EtherTheme.fontHgtHint + 2;
    local contentH = statusH + 6 + entryH + 6 + resetH + 6 + diagRowH + 6 + hintH + 2;

    panel:addModule("UI_DrivePanel_Title", contentH + 2, function(bx, by, bw)
        local ix = bx + EtherFormPanel.BOX_PAD_X;
        local iW = bw - EtherFormPanel.BOX_PAD_X * 2;
        local cy = by;

        -- ① 动态状态行
        local status = StatusRow:new(ix, cy, iW, statusH);
        status:initialise();
        status:instantiate();
        panel:_anchor(status);
        panel:addChild(status);
        cy = cy + statusH + 6;

        -- ② 巡航速度 (唯一速度旋钮, 0 = 自适应)
        cy = cy + placeCruiseEntryRow(panel, ix, cy, iW) + 6;

        -- ②.5 车辆重置 (宽限期兜底: 嵌墙/埋地时恢复高度 + 碰撞豁免续 15s)
        local resetBtn = UIButton:new(ix, cy, resetBtnW, resetH,
            tr("UI_DrivePanel_ResetVehicle"), function()
                resetVehicle();
            end, resetBtnW);
        resetBtn:initialise();
        resetBtn:instantiate();
        panel:addChild(resetBtn);
        cy = cy + resetH + 6;

        -- ②.6 诊断日志 (排障用, 默认关): 5Hz 状态采样 + 事件 + 路线转储 → CSV
        local diagCb = UICheckbox:new(ix, cy, tr("UI_DrivePanel_Diag"),
            autoDriveGetDiagnostics() ~= 0, function(checked)
                autoDriveSetDiagnostics(checked and 1 or 0);
            end);
        panel:addWidget(diagCb);
        cy = cy + diagRowH + 6;

        -- ③ 操作说明 (停止按钮已移除: 任意驾驶键当帧接管 = 停止)
        local hint = HintRow:new(ix, cy + 6, iW, tr("UI_DrivePanel_Hint"));
        hint:initialise();
        hint:instantiate();
        panel:_anchor(hint);
        panel:addChild(hint);
    end);
end

--*********************************************************
--* 战斗攻击模块盒 (追加进载具页, 2026-09-08): 自动导航期间
--* 三项恒定开启 (导航行为不变); 开关只控制手动驾驶时的可用性。
--*********************************************************
function EtherDriveCombatModule_addTo(panel)
    local rowH = math.max(18, EtherTheme.fontHgtSmall + 4);
    local contentH = 3 * (rowH + 6);

    panel:addModule("UI_DriveCombat_Title", contentH + 2, function(bx, by, bw)
        local ix = bx + EtherFormPanel.BOX_PAD_X;
        local cy = by;

        local function placeCheckbox(key, getter, setter)
            local checked = false;
            if type(getter) == "function" and getter() ~= 0 then checked = true; end
            local cb = UICheckbox:new(ix, cy, tr(key), checked, function(checked)
                if type(setter) == "function" then setter(checked and 1 or 0); end
            end);
            panel:addWidget(cb);
            cy = cy + rowH + 6;
        end

        placeCheckbox("UI_DriveCombat_Wiggle", autoDriveGetCombatWiggle, autoDriveSetCombatWiggle);
        placeCheckbox("UI_DriveCombat_ZombieKill", autoDriveGetCombatZombieKill, autoDriveSetCombatZombieKill);
        placeCheckbox("UI_DriveCombat_NoClip", autoDriveGetCombatNoClip, autoDriveSetCombatNoClip);
    end);
end

--*********************************************************
--* 头顶浮动提示 (四百八十一, 用户需求): 与自动修理同款 — HaloTextHelper 在人物
--* 头顶出字, 绿 = 正常/到达, 红 = 中止或失败; 不走聊天栏。
--* Java 侧 AutoDriveController 把"状态变化 / 终止原因 / 脱困重试"入队,
--* 这里按节拍轮询取空 (自动修理是同一套 OnTick + addText 用法)。
--*********************************************************
--* 轮询节流 (四百八十七, 用户要求更保守): 消息只会在秒级事件发生, 没必要每帧问 Java。
--* 250ms 一次 → 每 15 帧才调一次跨界, 提示最迟晚 0.25 秒出现, 肉眼不可辨。
local DRIVE_NOTICE_POLL_MS = 250;
local driveNoticeNextMs = 0;

local function driveFloat(key, param, isError)
    local player = getPlayer();
    if player == nil or HaloTextHelper == nil then return; end
    local params = nil;
    if param ~= nil and param ~= 0 then params = { n = param }; end
    local color = isError and HaloTextHelper.getColorRed() or HaloTextHelper.getColorGreen();
    HaloTextHelper.addText(player, tr(key, params), "[col=175,175,175], [/]", color);
end

local function driveNoticeTick()
    if type(autoDrivePollNotice) ~= "function" then return; end
    local now = getTimestampMs();
    if now < driveNoticeNextMs then return; end
    driveNoticeNextMs = now + DRIVE_NOTICE_POLL_MS;
    -- 一次只显示一条: HaloTextHelper 是把新串用分隔符**拼到已有串后面**而不是覆盖,
    -- 连发多条会挤成一大坨 (实测源码 addText 的 haloStr + separator + text)。
    -- 剩下的留在 Java 队列里, 下个节拍再取, 天然形成"一条一条往外冒"的节奏。
    local raw = autoDrivePollNotice();
    if raw == nil or raw == "" then return; end
    local key, param, err = string.match(raw, "^(.-)|(%-?%d+)|([01])$");
    if key ~= nil and key ~= "" then
        driveFloat(key, tonumber(param) or 0, err == "1");
    end
end

Events.OnTick.Add(driveNoticeTick);
