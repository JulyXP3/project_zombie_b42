require "ISUI/ISPanel"

--*********************************************************
--* Глобальные установки UI
--*********************************************************
UIItemTables = ISPanel:derive("UIItemTables");

local fontHeightSmall = getTextManager():getFontHeight(UIFont.Small)

--*********************************************************
--* Обработка prerender
--* 底部控制块的切角框画在子控件之下 (渲染序: prerender -> 子控件 -> render),
--* 与其它面板的"功能成框"风格一致。
--*********************************************************
function UIItemTables:prerender()
    ISPanel.prerender(self);
    local searchBox = self.searchBox;
    if searchBox ~= nil then
        EtherTheme.drawTileBox(self, searchBox.x, searchBox.y, searchBox.w, searchBox.h, false, 8);
    end
    if self.ctrlBox ~= nil then
        local b = self.ctrlBox;
        -- 实底 + 切角描边: 控制块成为独立"模块", 与上方列表明确分层不贴边
        self:drawRect(b.x, b.y, b.w, b.h, 0.45, 0.03, 0.05, 0.055);
        EtherTheme.drawTileBox(self, b.x, b.y, b.w, b.h, false, 8);
    end
end

--*********************************************************
--* Обработка render
--*********************************************************
function UIItemTables:render()
    ISPanel.render(self);

    -- 结果计数 (位置随底部控制块, 不再贴死 x=0)
    if self.totalTextX ~= nil then
        local td = EtherTheme.textDim;
        -- 标签与数值的拼接方式交给 UI_Fmt_LabelCount 模板
        self:drawText(tr("UI_Fmt_LabelCount", {
                label = getText("IGUI_DbViewer_TotalResult"),
                value = tostring(self.totalResult),
            }),
            self.totalTextX, self.totalTextY, td.r, td.g, td.b, 1, UIFont.Small)
    end

    -- 过滤行标签 (静态文案集中绘制, 避免 ISLabel 的 Medium 字号压住输入框)
    if self.filterLabels ~= nil then
        local tc = EtherTheme.text;
        for i = 1, #self.filterLabels do
            local l = self.filterLabels[i];
            self:drawText(l.text, l.x, l.y, tc.r, tc.g, tc.b, 1, UIFont.Small);
        end
    end
end

function UIItemTables:createChildren()
    ISPanel.createChildren(self);

    -- 统一排版参数 (与其它面板同一套): 外边距 / 盒内边距 / 控件高 / 间距
    local tm = getTextManager();
    local PAD = 16;
    local IP = 10;
    local GAP = EtherTheme.ctrlGap;
    local ctrlH = EtherTheme.ctrlH;
    local fhS = EtherTheme.fontHgtSmall;
    local boxW = self.width - PAD * 2;
    local innerX = PAD + IP;
    local innerW = boxW - IP * 2;

    local specs = {
        { key = "UI_ItemCreator_Button_AddItemX1", n = 1 },
        { key = "UI_ItemCreator_Button_AddItemX2", n = 2 },
        { key = "UI_ItemCreator_Button_AddItemX5", n = 5 },
        { key = "UI_ItemCreator_Button_AddItemX10", n = 10 },
    };
    local giveTitles = {};
    for i = 1, #specs do
        table.insert(giveTitles, getTranslate(specs[i].key));
    end
    local giveW = UIButton.measureGroupWidth(giveTitles);
    local maxGiveW = math.floor((innerW - GAP * (#specs - 1)) / #specs);
    if giveW > maxGiveW then giveW = maxGiveW; end

    local nameT = getTranslate("UI_ItemCreator_Title_FilterByName");
    local idT = getTranslate("UI_ItemCreator_Title_FilterById");
    local nlW = tm:MeasureStringX(UIFont.Small, nameT);
    local ilW = tm:MeasureStringX(UIFont.Small, idT);

    local pairEntW = math.floor((innerW - nlW - ilW - GAP * 3) / 2);
    local sideBySide = pairEntW >= 90;
    local nameStacked, idStacked = false, false;
    local nameEntW, idEntW = pairEntW, pairEntW;
    local filterCtrlRows, filterLabelRows = 1, 0;
    if not sideBySide then
        filterCtrlRows = 2;
        nameEntW = innerW - nlW - GAP;
        if nameEntW < 90 then
            nameStacked = true; nameEntW = innerW;
            filterLabelRows = filterLabelRows + 1;
        end
        idEntW = innerW - ilW - GAP;
        if idEntW < 90 then
            idStacked = true; idEntW = innerW;
            filterLabelRows = filterLabelRows + 1;
        end
    end

    local searchH = IP * 2 + filterCtrlRows * EtherTheme.entryH + (filterCtrlRows - 1) * GAP
        + filterLabelRows * (fhS + GAP);
    local rowFilterY = PAD + IP;
    self.searchBox = { x = PAD, y = PAD, w = boxW, h = searchH };

    local blockH = IP * 2 + ctrlH + GAP + fhS;
    local blockY = self.height - PAD - blockH;
    self.ctrlBox = { x = PAD, y = blockY, w = boxW, h = blockH };
    local rowBtnY = blockY + IP;
    self.totalTextX = innerX;
    self.totalTextY = rowBtnY + ctrlH + GAP;

    local listY = PAD + searchH + GAP;
    local listH = math.max(1, blockY - GAP - listY);

    self.datas = EtherFastList:new(PAD, listY, boxW, listH);
    self.datas:initialise();
    self.datas:instantiate();
    self.datas.itemheight = EtherTheme.listItemH
    self.datas.selected = 0;
    self.datas.joypadParent = self;
    self.datas.font = UIFont.NewSmall;
    self.datas.doDrawItem = self.drawDatas;
    EtherTheme.styleList(self.datas);
    self:addChild(self.datas);

    -- ================= 按钮行 (给物品 x1/x2/x5/x10 生成) =================
    local bx = innerX;
    local function spawnSelected(count)
        local sel = self.datas.selected;
        if self.datas.items == nil or sel < 1 or sel > #self.datas.items then return end
        local item = self.datas.items[sel].item;
        if item == nil then return end
        spawnItem(item:getFullName(), count);
    end

    for i = 1, #specs do
        local n = specs[i].n;
        local btn = UIButton:new(bx, rowBtnY, giveW, ctrlH, getTranslate(specs[i].key),
            function()
                spawnSelected(n);
            end, giveW);
        btn.fitTextHeight = true;
        btn:initialise();
        btn:instantiate();
        btn:setAnchorLeft(true);
        btn:setAnchorRight(false);
        btn:setAnchorTop(false);
        btn:setAnchorBottom(true);
        btn.isOnlyInGame = true;
        self:addChild(btn);
        table.insert(self.buttonList, btn);
        bx = bx + giveW + GAP;
    end

    -- ================= 过滤区 =================
    -- 形态(同排 / 各占一行 / 标签上置)与宽度已在块高计算处定好, 这里只摆放。
    -- cy 逐行推进, 与块高的累加顺序严格一致, 保证最后一行正好落在 IP 内边距之上。
    self.filterLabels = {};
    local cy = rowFilterY;
    local eDY = EtherTheme.entryLabelDY;   -- 输入行标签在 entryH 行内居中

    local nameLabelY, nameEntX, nameEntY;
    if nameStacked then
        nameLabelY = cy;
        nameEntX, nameEntY = innerX, cy + fhS + GAP;
        cy = nameEntY + EtherTheme.entryH + GAP;
    else
        nameEntX, nameEntY = innerX + nlW + GAP, cy;
        nameLabelY = cy + eDY;
        cy = cy + EtherTheme.entryH + GAP;
    end
    table.insert(self.filterLabels, { x = innerX, y = nameLabelY, text = nameT });

    self.filterByName = ISTextEntryBox:new("", nameEntX, nameEntY, nameEntW, EtherTheme.entryH);
    EtherTheme.styleEntry(self.filterByName);
    self.filterByName:initialise();
    self.filterByName:instantiate();
    self.filterByName.target = self;
    self.filterByName.itemsListFilter = self.filterName;
    self.filterByName.onTextChange = UIItemTables.onFilterChange;
    self.filterByName:setClearButton(true)
    self:addChild(self.filterByName);
    table.insert(self.filterWidgets, self.filterByName);

    local idLabelX, idLabelY, idEntX, idEntY;
    if sideBySide then
        -- 与名称同排: 接在名称输入框右侧
        idLabelX = nameEntX + nameEntW + GAP;
        idLabelY = nameEntY + eDY;
        idEntX, idEntY = idLabelX + ilW + GAP, nameEntY;
    elseif idStacked then
        idLabelX, idLabelY = innerX, cy;
        idEntX, idEntY = innerX, cy + fhS + GAP;
    else
        idLabelX, idLabelY = innerX, cy + eDY;
        idEntX, idEntY = innerX + ilW + GAP, cy;
    end
    table.insert(self.filterLabels, { x = idLabelX, y = idLabelY, text = idT });

    self.filterById = ISTextEntryBox:new("", idEntX, idEntY, idEntW, EtherTheme.entryH);
    EtherTheme.styleEntry(self.filterById);
    self.filterById:initialise();
    self.filterById:instantiate();
    self.filterById:setClearButton(true)
    self.filterById.target = self;
    self.filterById.itemsListFilter = self.filterType;
    self.filterById.onTextChange = UIItemTables.onFilterChange;
    self:addChild(self.filterById);
    table.insert(self.filterWidgets, self.filterById);

    self:updatePanel();
end

--*********************************************************
--* [一百 已移除] InvMng 自投链 (B2): 该链**必须两个在线玩家**才能产生任何效果 ——
--* 服务端转发循环显式跳过发送者自己的连接 (`GameServer.receiveInvMngGetItem:1530-1538`),
--* 自发恒为静默空操作; 而投给他人只会在对方客户端留下本地幻影物品 (服务端不建物/不落档)。
--* 单人红队环境无第二人 → 用户裁定放弃, 按钮/三语键/Lua 入口/Java 工具一并移除。
--* 结论留档见 analysis/InvMng管理员链-分析(不可用).md 与 B 设计方案 §B2。
--*********************************************************
--*********************************************************
--* Обновление панели
--*********************************************************
function UIItemTables:updatePanel()
    for i=1, #self.buttonList do
        local item = self.buttonList[i];
        if item.isOnlyInGame and getPlayer() == nil or getPlayer():isDead() then
            item:setEnable(false);
        end
    end
end


--*********************************************************
--* Инициализация списков
--*********************************************************
function UIItemTables:initList(module)
    self.totalResult = 0;
    for _, v in ipairs(module) do
        self.datas:addItem(v:getDisplayName(), v);
        self.totalResult = self.totalResult + 1;
    end
    -- 排序必须用 addItem 已存的 text (纯 Lua 字符串): 原比较器每次比较调两次
    -- getDisplayName(), N log N 次 Java 跨界 (全物品库数千条 ≈ 数万次) 是
    -- 物品页点开卡顿的主因; 原 displayCategoryNames/Map 收集后无人使用, 一并删除
    table.sort(self.datas.items, function(a,b) return not string.sort(a.text, b.text); end);
    -- 二百七十五 (L4): 预取小写字段 (名称直接 lower 已存 text 零跨界, ID 过一次跨界) —
    -- 逐键过滤改纯 Lua 匹配, 全库零 Java 跨界 (原每键每条 2 次跨界 + 2 次 lower, 打字卡顿主源)
    for _, e in ipairs(self.datas.items) do
        e.lname = string.lower(e.text);
        e.lfid = string.lower(e.item:getName());
    end
end

--*********************************************************
--* Обновление таблицы
--*********************************************************
function UIItemTables:update()
    self.datas.doDrawItem = self.drawDatas;
end

--*********************************************************
--* Фильтр по названию
--*********************************************************
function UIItemTables:filterName(widget, entry)
    -- 纯子串匹配 (plain): 物品名普遍含 ( ) : . 等字符, 走 Lua 模式会把括号当捕获组,
    -- 完整名称过滤匹配不到自身 -> 只能用短词过滤 -> 追踪按钮连带追踪同系列其它物品
    -- (原版 ISItemsListTable 同款缺陷, 此处有意偏离: 物品搜索要的是字面量不是模式)
    -- 二百七十五 (L4): 条目小写 lname 建表预取 + 过滤词小写每键预取 (widget.mcFilterLower)
    return string.find(entry.lname, widget.mcFilterLower, 1, true) ~= nil
end

--*********************************************************
--* Фильтр по ID
--*********************************************************
function UIItemTables:filterType(widget, entry)
    -- 二百七十五 (L4): 同 filterName — 条目 lfid 建表预取, 过滤词每键预取
    return string.find(entry.lfid, widget.mcFilterLower, 1, true) ~= nil
end

--*********************************************************
--* Применение фильтра при написании текста
--*********************************************************
function UIItemTables.onFilterChange(widget)
    local datas = widget.parent.datas;
    if not datas.fullList then datas.fullList = datas.items; end
    widget.parent.totalResult = 0;
    -- 二百七十五 (L4): 过滤词小写每键提一次 (原在过滤器内逐条重复 lower)
    for _, fw in ipairs(widget.parent.filterWidgets) do
        fw.mcFilterLower = string.lower(fw:getInternalText() or "");
    end
    datas:clear();
    for i,v in ipairs(datas.fullList) do -- check every items
        local add = true;
        for j,fw in ipairs(widget.parent.filterWidgets) do -- check every filters
            if not fw.itemsListFilter(self, fw, v) then
                add = false
                break
            end
        end
        if add then
            -- 用条目预存的 text (显示名): 旧代码传数字 i, 过滤后条目 text 会变成序号
            datas:addItem(v.text, v.item);
            widget.parent.totalResult = widget.parent.totalResult + 1;
        end
    end
    -- 物品标记状态已迁「雷达」页统一管理, 物品页过滤不再触碰 EtherItemSearch
end

--*********************************************************
--* Отрисовка данных
--*********************************************************
function UIItemTables:drawDatas(y, item, alt)
    if y + self:getYScroll() + self.itemheight < 0 or y + self:getYScroll() >= self.height then
        return y + self.itemheight
    end

    local a = 0.9;
    local th = EtherTheme;

    -- 耕种-播种同款列表行: 无列头/无分栏, 图标 + 名称 (名称取条目预存 text, 零逐帧跨界)
    EtherTheme.drawRowUnderlay(self, y, self.selected == item.index, alt, self.itemheight)

    local iconSize = fontHeightSmall;
    self:drawText(item.text, 25, y + 4, th.text.r, th.text.g, th.text.b, a, self.font);

    -- 二百七十五 (L3): 图标走 EtherTheme 缓存 (零逐帧桥调用/拼接/查表), 五页共用一份
    EtherTheme.drawItemIcon(self, item.item, y, iconSize);

    return y + self.itemheight;
end

--*********************************************************
--* Создание нового экземпляра меню
--*********************************************************
function UIItemTables:new (x, y, width, height)
    local menuTableData = ISPanel:new(x, y, width, height);
    setmetatable(menuTableData, self);
    menuTableData.listHeaderColor = {r=0.12, g=0.05, b=0.05, a=1.0};
    menuTableData.borderColor = EtherTheme.bloodDim;
    menuTableData.backgroundColor = {r=0, g=0, b=0, a=0};
    menuTableData.buttonBorderColor = {r=0.7, g=0.7, b=0.7, a=0.0};
    menuTableData.totalResult = 0;
    menuTableData.filterWidgets = {};
    menuTableData.buttonList = {};
    UIItemTables.instance = menuTableData;
    return menuTableData;
end