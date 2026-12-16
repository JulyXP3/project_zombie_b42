require "ISUI/ISPanel"

-- 战利品页：弹药刷取与开盒生成。
EtherLootRollPanel = ISPanel:derive("EtherLootRollPanel");

local fontHeightSmall = getTextManager():getFontHeight(UIFont.Small)

--*********************************************************
--* 布局登记 (createChildren 期间算好, prerender 统一绘制)
--*   _group 分组盒矩形 (三个功能分组各自成框, 建立边界感)
--*   _text  静态文案 (标题/标签/提示; 集中登记便于按宽度折行, 防各语言溢出)
--* 本面板不滚动 (无 setScrollChildren), 故可直接按内容坐标绘制。
--*********************************************************
function EtherLootRollPanel:_group(gx, gy, gw, gh)
    table.insert(self.groups, { x = gx, y = gy, w = gw, h = gh });
end

function EtherLootRollPanel:_text(tx, ty, text, col, font, hint)
    local t = {
        x = tx, y = ty, text = text,
        col = col or EtherTheme.text,
        font = font or UIFont.Small,
        header = false,
        -- hint=true: 说明文字, prerender 里走 EtherTheme.drawHintText 缩放绘制。
        -- 不能在 createChildren 里即时画: 此时面板还没挂到父节点, getAbsoluteX
        -- 拿到的是错误坐标, 而且 createChildren 只执行一次, 画完即丢 (实机:
        -- g1 提示消失、render 里逐帧画的钓鱼提示却正常, 即此因)。
        hint = hint or false,
    };
    table.insert(self.texts, t);
    return t;
end

-- 分区标题: Small 薄荷居中 (标题在功能分组盒内, 与全局标题语言一致)
function EtherLootRollPanel:_header(tx, ty, text, w)
    -- 二百七十七 (L7): 标题宽登记时测一次 — 原 prerender 每帧对 nil 补测 (×3 标题/帧)
    table.insert(self.texts, {
        x = tx, y = ty, text = text,
        header = true,
        w = w,
        textW = getTextManager():MeasureStringX(UIFont.Small, text),
    });
end

--*********************************************************
--* Обработка prerender
--* 分组盒与静态文案画在子控件之下 (PZ 渲染序: prerender -> 子控件 -> render)
--*********************************************************
function EtherLootRollPanel:prerender()
    self:setStencilRect(0, 10, self:getWidth(), self:getHeight() - 20);
    ISPanel.prerender(self);

    if self.localPlayer == nil then return end
    if self.groups == nil then return end

    -- 袋内弹匣刷取按钮标题随运行态切换
    if self.bagFarmBtn ~= nil then
        local want = (EtherAmmoFarm.bagFarm ~= nil)
            and getTranslate("UI_AmmoFarm_Stop") or getTranslate("UI_AmmoFarm_Start");
        if self.bagFarmBtn.title ~= want then self.bagFarmBtn.title = want end
    end

    for i = 1, #self.groups do
        local g = self.groups[i];
        EtherTheme.drawTileBox(self, g.x, g.y, g.w, g.h, false, 8);
    end
    for i = 1, #self.texts do
        local t = self.texts[i];
        if not t.hidden then
            if t.header then
                EtherTheme.drawSectionTitle(self, t.x, t.y, t.w, t.text, t.textW, "lines");
            elseif t.hint then
                EtherTheme.drawHintText(self, t.text, t.x, t.y, t.col);
            else
                self:drawText(t.text, t.x, t.y, t.col.r, t.col.g, t.col.b, t.col.a or 1, t.font);
            end
        end
    end
end

--*********************************************************
--* Обработка render (仅动态状态文字)
--*********************************************************
function EtherLootRollPanel:render()
    ISPanel.render(self);
    self:clearStencilRect();

    if self.localPlayer == nil then
        self:drawTextCentre(self.workInGameText, self.width / 2, self.height / 2, 1.0, 1.0, 1.0, 1.0, UIFont.Large)
        return
    end

    -- 生成状态 (生成中/已生成/失败; 空闲时无消息) —— 长消息按可用宽度折行,
    -- 且结果缓存 (render 每帧调用, 不能每帧测量)
    local src = EtherBoxPoison;
    local spawnStatus = tostring((src and src.message) or "")
    if spawnStatus ~= "" and self.statusX ~= nil then
        if self.statusCacheText ~= spawnStatus or self.statusCacheW ~= self.statusW then
            self.statusLines = EtherTheme.wrapHint(spawnStatus, self.statusW);
            self.statusCacheText = spawnStatus;
            self.statusCacheW = self.statusW;
        end
        local td = EtherTheme.textDim;
        -- 多行时整体上移, 使文字块相对按钮竖直居中 (说明文字按 hintScale 缩小绘制)
        local fhH = EtherTheme.fontHgtHint;
        local n = #self.statusLines;
        local y0 = self.statusY - math.floor((n - 1) * fhH / 2);
        for i = 1, n do
            EtherTheme.drawHintText(self, self.statusLines[i], self.statusX,
                y0 + (i - 1) * fhH, td, 0.9);
        end
    end

    -- 刷取状态 (空闲时无消息) —— 与生成状态同款折行缓存
    local farmMsg = tostring((EtherAmmoFarm and EtherAmmoFarm.message) or "");
    if farmMsg ~= "" and self.ammoStatusX ~= nil then
        if self.ammoStatusCacheText ~= farmMsg or self.ammoStatusCacheW ~= self.ammoStatusW then
            self.ammoStatusLines = EtherTheme.wrapHint(farmMsg, self.ammoStatusW);
            self.ammoStatusCacheText = farmMsg;
            self.ammoStatusCacheW = self.ammoStatusW;
        end
        for i = 1, #self.ammoStatusLines do
            EtherTheme.drawHintText(self, self.ammoStatusLines[i], self.ammoStatusX,
                self.ammoStatusY + (i - 1) * EtherTheme.fontHgtHint, EtherTheme.textDim, 0.9);
        end
    end
end

--*********************************************************
--* 物品列表过滤 (名称 + ID 双条件)
--*********************************************************
function EtherLootRollPanel:applyItemFilter()
    -- 纯子串匹配 (与 UIItemTables 修复同款): 物品名含 ( ) : . 等时
    -- Lua 模式匹配会把括号当捕获组, 完整名称失配; 名称/ID 用 initItemList
    -- 预取的小写字段, 逐键过滤零 Java 跨界 (原每键全库 2 次跨界/条)
    local nameTxt = string.lower(self.filterName:getInternalText() or "");
    local idTxt = string.lower(self.filterId:getInternalText() or "");
    self.datas:clear();
    self.totalResult = 0;
    for i, v in ipairs(self.fullList) do
        local okName = nameTxt == "" or string.find(v.lname, nameTxt, 1, true);
        local okId = idTxt == "" or string.find(v.lfid, idTxt, 1, true);
        if okName and okId then
            -- 行文本传名称 (修复前传数字 i, 行 text 会变成序号 — UIItemTables 同款遗留)
            self.datas:addItem(v.name, v.item);
            self.totalResult = self.totalResult + 1;
        end
    end
end

--*********************************************************
--* 列表行绘制 (名称 + 物品ID, 风格对齐 UIItemTables)
--*********************************************************
function EtherLootRollPanel:drawSpawnItem(y, item, alt)
    if y + self:getYScroll() + self.itemheight < 0 or y + self:getYScroll() >= self.height then
        return y + self.itemheight
    end

    local a = 0.9;
    local th = EtherTheme;

    EtherTheme.drawRowUnderlay(self, y, self.selected == item.index, alt, self.itemheight)
    EtherTheme.drawColumnLines(self, y, self.itemheight)

    local iconSize = fontHeightSmall;
    local clipX = self.columns[1].size
    local clipX2 = self.columns[2].size
    local clipY = math.max(0, y + self:getYScroll())
    local clipY2 = math.min(self.height, y + self:getYScroll() + self.itemheight)

    self:setStencilRect(clipX, clipY, clipX2 - clipX, clipY2 - clipY)
    self:drawText(item.text, 25, y + 4, th.text.r, th.text.g, th.text.b, a, self.font);
    self:clearStencilRect()

    local itemId = item.item:getFullName()
    if itemId == nil then itemId = item.item:getName() or "?" end
    self:drawText(itemId, self.columns[2].size + 10, y + 4, th.textDim.r, th.textDim.g, th.textDim.b, a, self.font);

    -- 二百七十五 (L3): 图标走 EtherTheme 缓存 (零逐帧桥调用/拼接/查表), 五页共用一份
    EtherTheme.drawItemIcon(self, item.item, y, iconSize);

    return y + self.itemheight;
end

--*********************************************************
--* 初始化全物品列表
--*********************************************************
function EtherLootRollPanel:initItemList()
    local items = getAllItems();
    local all = {};
    for i = 0, items:size() - 1 do
        local item = items:get(i);
        if item ~= nil and not item:getObsolete() and not item:isHidden() then
            -- 名称/物品ID 预取小写 (与陷阱页/物品页同款修法): 排序/过滤全程纯 Lua。
            -- 原比较器每次比较调两次 getDisplayName(), 全库 N log N 次 Java 跨界,
            -- 是点开页面卡顿主因 (开发日志 2026-08-30 物品页同款定罪)
            local name = item:getDisplayName();
            table.insert(all, {
                item = item, name = name,
                lname = string.lower(name),
                lfid = string.lower(item:getFullName() or ""),
            });
        end
    end
    table.sort(all, function(a, b) return not string.sort(a.lname, b.lname); end);

    self.fullList = all;
    self.totalResult = 0;
    self.datas:clear();
    for i, v in ipairs(all) do
        self.datas:addItem(v.name, v.item);
        self.totalResult = self.totalResult + 1;
    end
end

--*********************************************************
--* Создание дочерних элементов
--* 排版: 刷弹药与开盒生成各自一个切角盒,
--*   盒内统一 标题 -> 控件行 -> 提示 的节奏; 控件高度/内边距统一走
--*   EtherTheme.ctrlH / ctrlPadX / ctrlGap; 静态文案按内宽折行防各语言溢出。
--*********************************************************
function EtherLootRollPanel:createChildren()
    ISPanel.createChildren(self);

    if self.localPlayer == nil then return end

    local tm = getTextManager();
    local W, H = self.width, self.height;
    local PAD  = 16;                     -- 面板外边距
    local IP   = 12;                     -- 分组盒内边距
    local GAP  = EtherTheme.ctrlGap;     -- 控件/行间距
    local GGAP = 12;                     -- 分组之间间距
    local ctrlH = EtherTheme.ctrlH;
    local fhS  = EtherTheme.fontHgtSmall;
    local fhM  = EtherTheme.fontHgtMedium;
    local boxW = W - PAD * 2;
    local innerX = PAD + IP;
    local innerW = boxW - IP * 2;
    local labelDY = math.floor((ctrlH - fhS) / 2);   -- 标签相对控件行的垂直居中偏移

    self.groups = {};
    self.texts = {};

    -- ================= 分组1: 刷弹药 (嵌套背包弹匣, 仅多人) =================
    local g1y = 12;
    local cy = g1y + IP;
    self:_header(innerX, cy, getTranslate("UI_LootRoll_SectionFarm"), innerW);
    cy = cy + fhS + GAP;

    -- 前提说明 (按内宽折行)
    local hintT = getTranslate("UI_AmmoFarm_Hint");
    local hintLines = EtherTheme.wrapHint(hintT, innerW);
    for i = 1, #hintLines do
        self:_text(innerX, cy + (i - 1) * EtherTheme.fontHgtHint, hintLines[i],
            EtherTheme.textDim, UIFont.Small, true);
    end
    cy = cy + #hintLines * EtherTheme.fontHgtHint + GAP;

    -- 同一按钮起停; 标题按运行态切换
    local runT = getTranslate("UI_AmmoFarm_Start");
    local stopT = getTranslate("UI_AmmoFarm_Stop");
    local farmW = math.min(math.max(UIButton.measureWidth(runT), UIButton.measureWidth(stopT)), innerW);
    self.bagFarmBtn = UIButton:new(innerX, cy + EtherTheme.entryBtnDY, farmW, ctrlH, runT,
        function()
            if EtherAmmoFarm.bagFarm ~= nil then
                EtherAmmoFarm.stopBagFarm()
            else
                EtherAmmoFarm.startBagFarm()
            end
        end, farmW);
    self.bagFarmBtn:initialise();
    self.bagFarmBtn:instantiate();
    self.bagFarmBtn:setEnable(isClient());
    self:addChild(self.bagFarmBtn);
    cy = cy + EtherTheme.entryH + GAP;
    self.ammoStatusX = innerX;
    self.ammoStatusY = cy;
    self.ammoStatusW = innerW;
    cy = cy + EtherTheme.fontHgtHint * 2;
    self:_group(PAD, g1y, boxW, (cy - g1y) + IP);

    -- ================= 分组2: 开盒生成 (占据剩余高度) =================
    -- 单一生成方式 (BoxPoison): 物品列表 + 名称/ID 搜索 + 单次生成。
    local g3y = cy + IP + GGAP;
    -- 矮屏(窗口被钳制)时必须压缩本组而不是兜底撑高: 强制最小高度会把
    -- 盒底推出面板, 组内列表与搜索行全部越界 (实机多轮 "search food 重叠" 根因)。
    local g3h = H - g3y - PAD;
    if g3h < 150 then g3h = 150; end
    self:_group(PAD, g3y, boxW, g3h);

    cy = g3y + IP;
    self:_header(innerX, cy, getTranslate("UI_Spawn_Title"), innerW);
    cy = cy + EtherTheme.fontHgtSmall + GAP;

    -- 生成方式行: [开盒生成] ...................................... [数量 输入框]
    self:_text(innerX, cy + EtherTheme.entryLabelDY,
        getTranslate("UI_SpawnMode_Poison"), EtherTheme.text, UIFont.Small);
    local countLabelT = getTranslate("UI_Spawn_Count");
    local cntW = 56;
    local cntX = innerX + innerW - cntW;
    local labelW = tm:MeasureStringX(UIFont.Small, countLabelT);
    self.countLabel = self:_text(cntX - labelW - math.floor(GAP / 2),
        cy + EtherTheme.entryLabelDY, countLabelT, EtherTheme.text, UIFont.Small);
    self.countBox = ISTextEntryBox:new("1", cntX, cy, cntW, EtherTheme.entryH);
    EtherTheme.styleEntry(self.countBox);
    self.countBox:initialise();
    self.countBox:instantiate();
    self.countBox:setClearButton(false);
    self:addChild(self.countBox);
    cy = cy + EtherTheme.entryH + GAP;

    -- 过滤行: 名称 + ID (宽度不足时自动拆成两行, 避免标签压住输入框)
    local nameT = getTranslate("UI_ItemCreator_Title_FilterByName");
    local idT   = getTranslate("UI_ItemCreator_Title_FilterById");
    local nlW = tm:MeasureStringX(UIFont.Small, nameT);
    local ilW = tm:MeasureStringX(UIFont.Small, idT);
    -- 标签宽一律用**实测值**: 文案是按完整字符串绘制的, 把预算截短 (旧的 40% 限宽)
    -- 只会让长标签 (RU "ID предмета" ≈ 19 字符) 画到输入框上面 —— 放不下就拆两行,
    -- 每行的输入框按该行标签重算宽 (2026-09-21 布局审计, 578 宽实测)。
    local entW = math.floor((innerW - nlW - ilW - GAP * 3) / 2);
    local twoRows = entW < 90;
    if twoRows then
        entW = innerW - nlW - GAP;
        if entW < 60 then entW = 60; end
    end

    self:_text(innerX, cy + EtherTheme.entryLabelDY, nameT, EtherTheme.text, UIFont.Small);
    self.filterName = ISTextEntryBox:new("", innerX + nlW + GAP, cy, entW, EtherTheme.entryH);
    EtherTheme.styleEntry(self.filterName);
    self.filterName:initialise();
    self.filterName:instantiate();
    self.filterName:setClearButton(true);
    self.filterName.onTextChange = function() EtherLootRollPanel.applyItemFilter(self) end
    self:addChild(self.filterName);

    local idX, idY;
    if twoRows then
        cy = cy + EtherTheme.entryH + GAP;
        idX, idY = innerX, cy;
        entW = math.max(60, innerW - ilW - GAP);
    else
        idX = innerX + nlW + GAP + entW + GAP;
        idY = cy;
    end
    self:_text(idX, idY + EtherTheme.entryLabelDY, idT, EtherTheme.text, UIFont.Small);
    self.filterId = ISTextEntryBox:new("", idX + ilW + GAP, idY, entW, EtherTheme.entryH);
    EtherTheme.styleEntry(self.filterId);
    self.filterId:initialise();
    self.filterId:instantiate();
    self.filterId:setClearButton(true);
    self.filterId.onTextChange = function() EtherLootRollPanel.applyItemFilter(self) end
    self:addChild(self.filterId);
    cy = cy + EtherTheme.entryH + GAP;

    -- 底部区: 生成按钮行 + 使用提示 (自下而上: 提示 -> 按钮),
    -- 说明静态注册于按钮行之下, 列表高度随之自动收缩。
    local hintLinesP = EtherTheme.wrapHint(getTranslate("UI_BoxPoison_Hint"), innerW);
    local notesMax = #hintLinesP;
    -- 说明/警告是附注: 空间不够时**先砍它们的行** (红字警告优先于灰字提示),
    -- 保证列表至少 30px 且不压到生成按钮行 —— 窄窗口/长翻译实测 (620x620 fh19:
    -- 固定行数会把列表挤到 30px 下限, 直接盖在按钮上)。
    local listMinH = 30;
    local notesAvail = (g3y + g3h - IP - ctrlH - GAP * 2 - 16 - listMinH)
        - (cy + EtherTheme.listHeaderH);
    local notesLines = math.min(notesMax,
        math.max(0, math.floor(notesAvail / EtherTheme.fontHgtHint)));
    local notesH = notesLines * EtherTheme.fontHgtHint + GAP * 2;
    local bottomY = g3y + g3h - IP - ctrlH - notesH;
    -- 三百一十一: 按钮一律显示「生成」, 清单/单件的区别只体现在点击后的逻辑上,
    -- 宽度只按这一个文案取 (旧的双文案预留会白白占宽)
    local spawnTitle = getTranslate("UI_Spawn_Button");
    local spawnW = UIButton.measureWidth(spawnTitle);
    if spawnW > innerW then spawnW = innerW; end

    -- 列表: 填满过滤行与底部行之间。
    -- 注意: ISScrollingListBox 的列头画在列表 y 之上(自身边界外, 见 UIItemTables 建在 y=25),
    -- 故这里为列头预留一段高度, 否则 "Name/Item ID" 会压到上方过滤行。
    local hdrH = EtherTheme.listHeaderH;   -- 与列表 itemheight 同源, 防表头顶穿上方搜索行
    local listY = cy + hdrH;
    -- 列表压缩适配 + 16px 分离带; 空间不足时收缩列表, 绝不顶穿搜索行
    local listH = bottomY - 16 - listY;
    -- 不设"最小 30px": 空间不足时让列表自己变矮 —— 强行撑高会盖住下方生成按钮行,
    -- 越出分组盒 (800x600 级页面实测)。正常尺寸下 notesLines 的预算已保证 listH ≥ 30,
    -- 这里只兜住页面整体装不下的退化情形 (内容仍然齐全, 只是列表变矮)。
    if listH < 1 then listH = 1; end

    self.datas = EtherFastList:new(innerX, listY, innerW, listH);
    self.datas:initialise();
    self.datas:instantiate();
    self.datas.itemheight = EtherTheme.listItemH
    self.datas.selected = 0;
    self.datas.joypadParent = self;
    self.datas.font = UIFont.NewSmall;
    self.datas.doDrawItem = self.drawSpawnItem;
    EtherTheme.styleList(self.datas);
    self.datas.drawBorder = false;      -- 分组盒已提供边框, 避免直角边框与切角框重叠
    self.datas:addColumn(getTranslate("UI_ItemCreator_Title_ItemName"), 0);
    self.datas:addColumn(idT, math.floor(innerW * 0.6));
    self:addChild(self.datas);

    self:initItemList();

    self.spawnBtn = UIButton:new(innerX, bottomY, spawnW, ctrlH, spawnTitle,
    function()
        local sel = self.datas.selected;
        if self.datas.items == nil or sel < 1 or sel > #self.datas.items then
            print("[Spawn] select an item first")
            return
        end
        local item = self.datas.items[sel].item;
        if item == nil then return end
        -- 开盒生成: 给背包载体 modData 写投毒键并上行, 再正常跑对应合成即出物
        local count = tonumber(self.countBox:getInternalText()) or 1;
        EtherBoxPoison.trigger(item:getFullName(), count);
    end, spawnW)
    self.spawnBtn:initialise();
    self.spawnBtn:instantiate();
    self.spawnBtn.isOnlyInGame = true;
    self:addChild(self.spawnBtn);

    -- 使用提示 (按钮行之下, 按内宽折行静态注册)
    local y0 = bottomY + ctrlH + GAP;
    for i = 1, math.min(#hintLinesP, notesLines) do
        self:_text(innerX, y0, hintLinesP[i], EtherTheme.textDim, UIFont.Small, true);
        y0 = y0 + EtherTheme.fontHgtHint;
    end

    -- 状态文字区域 (按钮行右侧): 只显示动态状态消息 (生成中/已生成/失败),
    -- 空闲时留空 —— 使用提示已改为底部静态注册, 不再在此兜底。
    self.statusX = innerX + spawnW + GAP * 3;
    self.statusY = bottomY + labelDY;
    self.statusW = (innerX + innerW) - self.statusX;
    if self.statusW < 60 then self.statusW = 60; end
end

--*********************************************************
--* Создание нового экземпляра меню
--*********************************************************
function EtherLootRollPanel:new(posX, posY, width, height)
    local menuTableData = {};

    menuTableData = ISPanel:new(posX, posY, width, height);
    setmetatable(menuTableData, self);
    menuTableData.background = true;
	menuTableData.backgroundColor = {r=0.0, g=0.0, b=0.0, a=0.0};
	menuTableData.borderColor = {r=0.0, g=0.0, b=0.0, a=0.0};
    menuTableData.moveWithMouse = true;
    menuTableData.workInGameText = getTranslate("UI_LootRoll_WorkInGame");
    menuTableData.localPlayer = getPlayer();
    menuTableData.fullList = {};
    menuTableData.totalResult = 0;
    menuTableData.groups = {};        -- 分组盒矩形 (createChildren 填充)
    menuTableData.texts = {};         -- 静态文案 (createChildren 填充)
    self.__index = self;

    return menuTableData;
end