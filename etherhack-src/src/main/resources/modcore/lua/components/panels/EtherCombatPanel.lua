require "ISUI/ISPanel"

--*********************************************************
--* EtherCombatPanel: 战斗页 (2026-09-05 用户立项: 战斗功能自「角色」页拆出,
--* 「角色」页同名更改为「生存」—— 只留生存/状态类作弊)
--*
--*   - 战斗强化 (自角色页整组迁入): 攻速倍率/攻击距离加成 + 秒杀/暴击率90%/
--*     枪械只爆头/百发百中/免后座/群攻/无限弹药/不卡壳;
--*     新增「超级群攻」数值行 (研判 超级群攻-研判(未实现).md §五.4):
--*     输入=每次挥击命中上限 (10-20, 即时钳制仅存值); [应用]=生效 (恒全向扇面,
--*     属主僵尸不再逐目标发包, 伤害走本地结算); [重置]=还原原版;
--*     门控为挥击实时读取 — 应用/重置后下一次挥击即切换。
--*********************************************************

EtherCombatPanel = EtherFormPanel:derive("EtherCombatPanel");

--*********************************************************
--* 模块内说明行: 二百七十五 (L8) 下沉 EtherFormPanel 共用 ModuleHint
--* (原为本页私有逐字节拷贝), 本页直接引用全局, 不再本地定义。
--*********************************************************

--*********************************************************
--* 复选框网格预排/摆放: 二百七十五 (L8) 下沉 EtherFormPanel.planGrid/placeGrid
--* (原为战斗/角色两页逐行相同拷贝), 本地别名保持调用点不变。
--*********************************************************
local planGrid = EtherFormPanel.planGrid;
local placeGrid = EtherFormPanel.placeGrid;

--*********************************************************
--* 数值输入行 (角色页同款布局) + 生效分离扩展 (研判 §五.4):
--* spec.onTextChanged ~= nil 时为"分离模式" — 输入只即时钳制存值 (不切生效状态),
--* [应用] = spec.apply(num) 生效; [重置] = 回填默认值 + spec.resetFn() 还原。
--* 未提供时保持角色页原行为 (输入即应用)。
--*********************************************************
local function entryRowHeight(innerW, titleKey)
    local tm = getTextManager();
    local title = tr(titleKey);
    local gap = EtherTheme.ctrlGap;
    local btnW = UIButton.measureGroupWidth({
        tr("UI_CharacterPanel_ApplyButton"), tr("UI_CharacterPanel_ResetButton") });
    local ctrlW = EtherFormPanel.ENTRY_W + (gap + btnW) * 2;
    local twoLine = tm:MeasureStringX(UIFont.Small, title) + gap + ctrlW > innerW;
    if twoLine then
        return EtherTheme.fontHgtSmall + 4 + EtherTheme.entryH;
    end
    return math.max(EtherTheme.entryH, EtherTheme.ctrlH);
end

local function placeEntryRow(panel, bx, by, innerW, spec)
    local tm = getTextManager();
    local title = tr(spec.title);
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

    local entry = ISTextEntryBox:new(tostring(spec.getInitial()), cx, ctrlY, entryW, rowH);
    EtherTheme.styleEntry(entry);
    entry:initialise();
    entry:instantiate();

    local function readNum()
        local num = tonumber(entry:getText());
        if num ~= nil then
            if num < spec.minValue then num = spec.minValue; end
            if num > spec.maxValue then num = spec.maxValue; end
        end
        return num;
    end
    local function applyEntry()
        local num = readNum();
        if num ~= nil then spec.apply(num); end
    end
    if spec.onTextChanged ~= nil then
        entry.onTextChange = function()
            local num = readNum();
            if num ~= nil then spec.onTextChanged(num); end
        end;
    else
        entry.onTextChange = applyEntry;
    end
    panel:addWidget(entry);

    local bx2 = cx + entryW + gap;
    local applyBtn = UIButton:new(bx2, ctrlY + EtherTheme.entryBtnDY, btnW,
        EtherTheme.ctrlH, tr("UI_CharacterPanel_ApplyButton"), applyEntry, btnW);
    applyBtn:initialise();
    applyBtn:instantiate();
    panel:addChild(applyBtn);

    local resetBtn = UIButton:new(bx2 + btnW + gap, ctrlY + EtherTheme.entryBtnDY, btnW,
        EtherTheme.ctrlH, tr("UI_CharacterPanel_ResetButton"), function()
            entry:setText(spec.resetText);
            if spec.resetFn ~= nil then
                spec.resetFn();
            else
                applyEntry();
            end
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
--* 构建表单内容 (基类 createChildren 回调): 战斗强化
--*********************************************************
function EtherCombatPanel:build()
    local w = self:_rowContentW();
    local innerW = w - EtherFormPanel.BOX_PAD_X * 2;
    local tm = getTextManager();

    -- ① 战斗强化 (自角色页整组迁入 + 超级群攻)
    local combatItems = {
        -- 特例: 关闭时额外还原武器数据 (与原版一致)
        { key = "UI_CharacterPanel_InstantKill",
          on = function(c) toggleExtraDamage(c); if not c then resetWeaponsStats(); end end,
          get = isExtraDamage },
        { key = "UI_CharacterPanel_CritMax",          on = toggleCritMax,        get = isCritMax },
        { key = "UI_CharacterPanel_HeadshotOnly",     on = toggleHeadshotOnly,   get = isHeadshotOnly },
        { key = "UI_CharacterPanel_AlwaysHit",        on = toggleAlwaysHit,      get = getAlwaysHit },
        { key = "UI_CharacterPanel_MultiHitZombies",  on = toggleMultiHitZombies, get = isMultiHitZombies },
        { key = "UI_CharacterPanel_NoJam",            on = toggleNoJam,          get = isNoJam },
        -- 关窗射击 (二百一十七): 手持枪械时关着完好车窗也可车内瞄准开火 (仅枪械;
        -- 门控为 IsoPlayer 车内攻击分支的读取点, 随时开关即时生效)
        { key = "UI_CharacterPanel_ShootThroughWindow", on = toggleShootThroughWindow, get = isShootThroughWindow },
    };
    local rows, gridH, colW = planGrid(combatItems, innerW);
    local hintH = #EtherTheme.wrapHint(tr("UI_CharacterPanel_CombatHint"), innerW - 8) * EtherTheme.fontHgtHint + 2;
    local combatEntries = {
        {   -- 攻速倍率: IsoGameCharacter.calculateCombatSpeed 返回值乘数 (原版 clamp 之后再乘)
            title = "UI_Exploit_CombatSpeedMultiplierTitle",
            minValue = 1.0, maxValue = 2.5, resetText = "1.0",
            getInitial = function()
                if type(getCombatSpeedMultiplier) == "function" then return getCombatSpeedMultiplier(); end
                return 1.0;
            end,
            apply = function(num) setCombatSpeedMultiplier(num); end,
        },
        {   -- 攻击距离加成 (格): 近战最远 = 原版maxRange+加成, 服务器复核线+5 之内留 1 格冗余
            title = "UI_Exploit_AttackRangeBonusTitle",
            minValue = 0.0, maxValue = 4.0, resetText = "0.0",
            getInitial = function()
                if type(getAttackRangeBonus) == "function" then return getAttackRangeBonus(); end
                return 0.0;
            end,
            apply = function(num) setAttackRangeBonus(num); end,
        },
        {   -- 超级群攻 (研判 §五.4): 输入=数量 (仅存值), [应用]=生效(恒全向), [重置]=还原
            title = "UI_CharacterPanel_SuperMultiHitTitle",
            minValue = 10, maxValue = 20, resetText = "10",
            getInitial = function()
                if type(getSuperMultiHitCount) == "function" then return getSuperMultiHitCount(); end
                return 10;
            end,
            onTextChanged = function(num)
                if type(setSuperMultiHitCount) == "function" then setSuperMultiHitCount(num); end
            end,
            apply = function(num)
                if type(setSuperMultiHitCount) == "function" then setSuperMultiHitCount(num); end
                if type(toggleSuperMultiHit) == "function" then toggleSuperMultiHit(true); end
            end,
            resetFn = function()
                if type(setSuperMultiHitCount) == "function" then setSuperMultiHitCount(10); end
                if type(toggleSuperMultiHit) == "function" then toggleSuperMultiHit(false); end
            end,
        },
    };
    -- 说明行 (超级群攻专属, 内容以"超级群攻:"开头) 贴在最后一个数值行
    -- (超级群攻) 的正下方, 归属一眼可见
    local combatH = gridH;
    for ei = 1, #combatEntries do
        combatH = combatH + 6 + entryRowHeight(innerW, combatEntries[ei].title);
    end
    combatH = combatH + 6 + hintH;

    self:addModule("UI_CharacterPanel_Group_Combat", combatH + 2, function(bx, by, bw)
        local ix = bx + EtherFormPanel.BOX_PAD_X;
        local iW = bw - EtherFormPanel.BOX_PAD_X * 2;
        local cy = by;
        placeGrid(self, rows, ix, cy, colW);
        cy = cy + gridH;
        local ey = cy + 6;
        for ei = 1, #combatEntries do
            ey = ey + placeEntryRow(self, ix, ey, iW, combatEntries[ei]) + 6;
        end
        local hint = ModuleHint:new(ix, ey, iW, tr("UI_CharacterPanel_CombatHint"));
        hint:initialise();
        hint:instantiate();
        self:_anchor(hint);
        self:addChild(hint);
    end);

end

--*********************************************************
--* :new / :createChildren / :prerender / :render / :onMouseWheel
--* 全部继承自 EtherFormPanel, 无需重写。
--*********************************************************
