/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  se.krka.kahlua.converter.KahluaConverterManager
 *  se.krka.kahlua.integration.annotations.LuaMethod
 *  se.krka.kahlua.j2se.J2SEPlatform
 *  se.krka.kahlua.vm.KahluaTable
 *  se.krka.kahlua.vm.Platform
 *  zombie.Lua.LuaManager
 *  zombie.SandboxOptions
 *  zombie.characterTextures.BloodBodyPartType
 *  zombie.characters.CharacterStat
 *  zombie.characters.IsoPlayer
 *  zombie.characters.IsoZombie
 *  zombie.core.Color
 *  zombie.core.Core
 *  zombie.core.textures.Texture
 *  zombie.inventory.InventoryItem
 *  zombie.inventory.types.HandWeapon
 *  zombie.iso.IsoWorld
 *  zombie.network.GameClient
 *  zombie.network.GameServer
 *  zombie.network.ServerOptions
 *  zombie.network.ZomboidNetData
 *  zombie.vehicles.BaseVehicle
 */
package modcore.core;

import modcore.core.ChatAPI;
import modcore.core.CorpseSpawnAPI;
import modcore.core.ZombieGatherAPI;
import modcore.core.LuaMethods;
import modcore.core.CoreMain;
import modcore.core.RadioXpAPI;
import modcore.core.RecipeAPI;
import modcore.core.WornSpawnAPI;
import modcore.core.ServerSyncBlocker;
import modcore.GameClientWrapper;
import modcore.annotations.LuaEvents;
import modcore.annotations.SubscribeLuaEvent;
import modcore.utils.ColorUtils;
import modcore.utils.ConfigStash;
import modcore.utils.ConfigUtils;
import modcore.utils.EventSubscriber;
import modcore.utils.Exposer;
import modcore.utils.FieldCache;
import modcore.utils.Logger;
import modcore.utils.PlayerUtils;
import modcore.utils.PacketRateLimiter;
import modcore.utils.WorldRef;
import modcore.core.MousePickAPI;
import modcore.core.TimedActionReceipt;
import modcore.utils.Rendering;
import modcore.utils.VehicleUtils;
import modcore.utils.ZombieUtils;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import se.krka.kahlua.converter.KahluaConverterManager;
import se.krka.kahlua.integration.annotations.LuaMethod;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.Platform;
import zombie.Lua.LuaManager;
import zombie.SandboxOptions;
import zombie.characterTextures.BloodBodyPartType;
import zombie.characters.BodyDamage.BodyPart;
import zombie.characters.CharacterStat;
import zombie.characters.IsoPlayer;
import zombie.characters.IsoZombie;
import zombie.characters.animals.IsoAnimal;
import zombie.core.Color;
import zombie.core.Core;
import zombie.core.PerformanceSettings;
import zombie.core.Translator;
import zombie.core.skinnedmodel.visual.ItemVisual;
import zombie.core.textures.Texture;
import zombie.inventory.InventoryItem;
import zombie.inventory.types.Clothing;
import zombie.inventory.types.HandWeapon;
import zombie.iso.IsoCell;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoObject;
import zombie.iso.IsoWorld;
import zombie.iso.LightingJNI;
import zombie.network.GameClient;
import zombie.network.GameServer;
import zombie.network.IsoObjectID;
import zombie.network.PacketTypes;
import zombie.network.packets.INetworkPacket;
import zombie.network.ZomboidNetData;
import zombie.popman.animal.AnimalInstanceManager;
import zombie.scripting.objects.VehicleScript;
import zombie.vehicles.BaseVehicle;
import zombie.vehicles.VehiclePart;

public class CoreAPI {
    private SafeExposer exposer;
    final ConcurrentHashMap<String, Texture> textureCache = new ConcurrentHashMap();
    private final ConcurrentHashMap<String, float[]> originalWeaponStats = new ConcurrentHashMap();
    public Color mainUIAccentColor;
    public Color vehiclesUIColor;
    public Color zombiesUIColor;
    public Color playersUIColor;
    public Color animalsUIColor;
    public boolean isPlayerInSafeTeleported;
    public boolean isMultiHitZombies = true;
    public boolean isExtraDamage;
    public boolean isTimedActionCheat;
    public boolean isEnableGodMode;
    public boolean isEnableNoclip;
    public boolean isEnableInvisible;
    public boolean isEnableNightVision;
    public boolean isZombieDontAttack;
    public boolean isHeadshotOnly;
    public boolean isAlwaysHit;
    public boolean isSuperMultiHit;
    public int superMultiHitCount = 10;
    public boolean isBypassDebugMode;
    public boolean initialCoreDebugCaptured;
    public boolean initialCoreDebug;
    public boolean isUnlimitedCarry;
    public boolean isConnectFlags;
    public boolean isUnlimitedCondition;
    public boolean isUnlimitedEndurance;
    public boolean isCritMax;
    public float combatSpeedMultiplier = 1.0f;
    public int movementSpeedMultiplier = 1;
    public float attackRangeBonus = 0.0f;
    public boolean isAutoRepairItems;
    public boolean isRepairClothing;
    public boolean isPadClothing;
    /** 按键绑定 (2026-09-09 框架): featureId -> 键码; 键盘 1..~240, 鼠标合成键 10000+按钮号
     *  (UIManager 把鼠标按下以 OnKeyPressed(10000+btn) 触发, 与键盘同通道统一分发) */
    public java.util.Map<String, Integer> keyBindings = new java.util.HashMap<>();
    private static final java.util.Map<String, Integer> DEFAULT_KEY_BINDS = new java.util.HashMap<>();
    static {
        DEFAULT_KEY_BINDS.put("menu", 210); // 呼出菜单: 默认 Insert
    }
    public boolean isDisableFatigue;
    public boolean isDisableHunger;
    public boolean isDisableThirst;
    public boolean isDisableDrunkenness;
    public boolean isDisableAnger;
    public boolean isDisableFear;
    public boolean isDisablePain;
    public boolean isDisablePanic;
    public boolean isDisableMorale;
    public boolean isDisableStress;
    public boolean isDisableSickness;
    public boolean isDisableStressFromCigarettes;
    public boolean isDisableSanity;
    public boolean isDisableBoredomLevel;
    public boolean isDisableUnhappynessLevel;
    public boolean isDisableWetness;
    public boolean isDisableInfectionLevel;
    public boolean isDisableFakeInfectionLevel;
    public boolean isOptimalCalories;
    public boolean isOptimalWeight;
    public boolean isVisualsEnable = true;
    public boolean isVisualsVehiclesEnable;
    public boolean isVisualsZombiesEnable;
    public boolean isVisualDrawLineToZombies;
    public boolean isVisualDrawPlayerNickname;
    public boolean isVisualDrawPlayerInfo;
    public boolean isVisualDrawLineToVehicle;
    public boolean isVisualDrawLineToPlayers;
    // 二百二十六 动物 ESP: 标记开关 / 雷达连线开关 / 物种筛选
    // 三百零一 物种多选: animalSpeciesFilter 存逗号分隔的物种 id; isAnimalSpeciesAll = 「全部」模式。
    // 两者必须分开: 自定义模式下空串 = 一种都不显示 (与「全部」区分), 旧配置无 k86 时按空串推断全部。
    public boolean isVisualsAnimalsEnable;
    public boolean isVisualDrawLineToAnimals;
    public boolean isAnimalSpeciesAll = true;
    public String animalSpeciesFilter = "";
    /** 多选追踪清单 (2026-11-12): 分号分隔的物品全名, 只存选择, 不统计数量。 */
    public String watchlist = "";
    public String furnitureWatchlist = "";
    public int furnitureScanLayerMode = 2;
    /** 载具追踪清单: 分号分隔的车型键 (完整脚本 ID), 与物品/家具分别保存。 */
    public String vehicleWatchlist = "";
    public int vehicleScanLayerMode = 0;
    /** 多选集合解析缓存 (逐帧渲染路径; 键 = 参与切分的原串)。 */
    private String animalSpeciesSetKey;
    private java.util.HashSet<String> animalSpeciesSet;
    // 二百三十四 牲畜拖车 ESP: 追踪动物拖车 (部件 TrailerAnimalFood 判定; 颜色复用载具 ESP 色)
    public boolean isVisualsTrailersEnable;
    public boolean isVisualEnable360Vision = true;
    public boolean isMapDrawLocalPlayer = true;
    public boolean isMapDrawAllPlayers;
    public boolean isMapDrawVehicles;
    public boolean isMapDrawZombies;
    public boolean isMapDrawItems;
    /** Item radar layer preset: 0 = all loaded floors, 1 = player +-2, 2 = current floor only. */
    public int itemScanLayerMode;
    public boolean isMinimapOpen;
    // 位置记忆 (二百零八): 小地图/主面板上次关闭位置; -1 = 无记忆 (按默认位置打开)
    public float minimapPosX = -1.0f;
    public float minimapPosY = -1.0f;
    public float mainPanelPosX = -1.0f;
    public float mainPanelPosY = -1.0f;
    public boolean isNoJam;
    /** 二百一十七 「关窗射击」: 开且手持远程武器时车窗门控读取点视为「窗不可命中」(见 WindowShotPatch)。 */
    public boolean isShootThroughWindow;
    public boolean isNoMuscleStrain;
    public boolean isCharCreateAllTraits;
    public boolean isCharCreateMaxSkills;
    public boolean isCharCreateAllClothes;
    public final java.util.ArrayList<String> charCreateCustomTraits = new java.util.ArrayList<String>();
    public final java.util.HashMap<String, Integer> charCreateCustomSkillLevels = new java.util.HashMap<String, Integer>();

    public void clearCharCreateCustom() {
        this.charCreateCustomTraits.clear();
        this.charCreateCustomSkillLevels.clear();
    }
    public boolean isVehicleInstantStart;
    public boolean isFullbright;
    /** 试验性 (一百一十八): 早发 Login (默认关, 用配置文件开启)。 */
    private boolean fullbrightApplied;
    private int fullbrightSavedViewConeOpacity = 3;

    public static File configDir() {
        File dir = new File(zombie.core.Core.getInstance().getMyDocumentFolder(), "modcore/config");
        if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IllegalStateException("Cannot create user configuration directory: " + dir);
        }
        return dir;
    }

    /** 载具 ESP 默认颜色: 亮粉色 (2026-11-12 用户要求, 替换不醒目的旧紫色)。 */
    private static Color defaultVehicleUIColor() {
        return new Color(255, 60, 170);
    }

    /** 旧默认紫色 (150,150,200): 仅用于把未自定义过的配置迁移到新默认。 */
    private static boolean isLegacyVehicleColor(Color color) {
        return color != null
                && Math.round(color.r * 255.0f) == 150
                && Math.round(color.g * 255.0f) == 150
                && Math.round(color.b * 255.0f) == 200;
    }

    /*
     * A3 (2026-09-13, analysis/DLL分析/A-隐蔽性加固-设计方案(待实施).md):
     * 配置键名中性化 —— 落盘的 .properties 里不再出现任何"自证词"键名
     * (旧键名如 GodMode/Noclip/AlwaysHit 直接可读)。语义键 → 中性码,
     * 存盘前正映射、读盘后逆映射, 旧配置文件无需手工迁移: 旧键在首次读入后
     * 即生效, 下一次存盘自动以新键覆写。代码 ↔ 语义对照只保留在本表
     * (仓库内可审计), 不落盘。新增功能键一律走本表 + 中性码。
     */
    private static final java.util.Map<String, String> CONFIG_KEY_CODES = new java.util.HashMap<String, String>();
    private static final java.util.Map<String, String> CONFIG_CODE_TO_KEY = new java.util.HashMap<String, String>();
    static {
        String[][] m = {
            {"isPlayerInSafeTeleported", "k01"}, {"isMultiHitZombies", "k02"},
            {"isExtraDamage", "k03"}, {"isTimedActionCheat", "k04"},
            {"isEnableGodMode", "k05"}, {"isEnableNoclip", "k06"},
            {"isEnableInvisible", "k07"}, {"isEnableNightVision", "k08"},
            {"isZombieDontAttack", "k09"},
            // 2026-11-15: k88(快速装填) 退休, 空号禁止复用。
            {"isHeadshotOnly", "k11"}, {"isAlwaysHit", "k12"},
            {"isSuperMultiHit", "k13"}, {"superMultiHitCount", "k14"},
            {"isBypassDebugMode", "k15"}, {"isUnlimitedCarry", "k16"},
            {"isUnlimitedEndurance", "k18"},
            // 2026-11-11: k10(提高枪械射速)、k19(无限弹药)、k20(单人刷弹药数量) 退休, 空号禁止复用。
            {"isCritMax", "k21"}, {"combatSpeedMultiplier", "k22"},
            {"attackRangeBonus", "k23"}, {"isAutoRepairItems", "k24"},
            {"isRepairClothing", "k25"}, {"isPadClothing", "k26"},
            {"isBlockCompileLuaWithBadWords", "k27"},
            {"isBlockCompileLuaAboutmodcore", "k28"},
            {"isBlockCompileDefaultLua", "k29"},
            {"isDisableFatigue", "k30"}, {"isDisableHunger", "k31"},
            {"isDisableThirst", "k32"}, {"isDisableDrunkenness", "k33"},
            {"isDisableAnger", "k34"}, {"isDisableFear", "k35"},
            {"isDisablePain", "k36"}, {"isDisablePanic", "k37"},
            {"isDisableMorale", "k38"}, {"isDisableStress", "k39"},
            {"isDisableSickness", "k40"},
            {"isDisableStressFromCigarettes", "k41"},
            {"isDisableSanity", "k42"}, {"isDisableBoredomLevel", "k43"},
            {"isDisableUnhappynessLevel", "k44"}, {"isDisableWetness", "k45"},
            {"isDisableInfectionLevel", "k46"},
            {"isDisableFakeInfectionLevel", "k47"},
            {"isOptimalCalories", "k48"}, {"isOptimalWeight", "k49"},
            {"isVisualsEnable", "k50"}, {"isVisualsVehiclesEnable", "k51"},
            {"isVisualsZombiesEnable", "k52"},
            {"isVisualDrawLineToZombies", "k53"},
            {"isVisualDrawPlayerNickname", "k54"},
            {"isVisualDrawPlayerInfo", "k55"},
            {"isVisualDrawLineToVehicle", "k56"},
            {"isVisualDrawLineToPlayers", "k57"},
            {"isVisualEnable360Vision", "k58"},
            {"isMapDrawLocalPlayer", "k59"}, {"isMapDrawAllPlayers", "k60"},
            {"isMapDrawVehicles", "k61"}, {"isMapDrawZombies", "k62"},
            {"isMapDrawItems", "k63"},
            {"isNoJam", "k64"}, {"isNoMuscleStrain", "k65"},
            {"isCharCreateAllTraits", "k67"}, {"isCharCreateMaxSkills", "k68"},
            {"isCharCreateAllClothes", "k69"},
            {"charCreateCustomTraits", "k70"},
            {"charCreateCustomSkillLevels", "k71"},
            {"isVehicleInstantStart", "k72"}, {"isFullbright", "k73"},
            {"isConnectFlags", "k74"},
            // 位置记忆 (二百零八): k75/k76/k79/k80 — **跳过 k77** (二百零四 isAutoDrinkMix
            // 曾用过, 二百零五删除后老配置可能残留布尔值, 重映射为 float 会在解析时炸)
            {"minimapPosX", "k75"}, {"minimapPosY", "k76"},
            {"mainPanelPosX", "k79"}, {"mainPanelPosY", "k80"},
            {"isShootThroughWindow", "k81"},
            {"isVisualsAnimalsEnable", "k82"},
            {"isVisualDrawLineToAnimals", "k83"},
            {"animalSpeciesFilter", "k84"},
            {"isVisualsTrailersEnable", "k85"},
            {"isAnimalSpeciesAll", "k86"},
            {"watchlist", "k87"},
            {"itemScanLayerMode", "k88"},
            {"movementSpeedMultiplier", "k89"},
            {"furnitureWatchlist", "k90"},
            {"furnitureScanLayerMode", "k91"},
            {"vehicleWatchlist", "k92"},
            {"vehicleScanLayerMode", "k93"},
        };
        for (String[] e : m) {
            CONFIG_KEY_CODES.put(e[0], e[1]);
            CONFIG_CODE_TO_KEY.put(e[1], e[0]);
        }
    }

    /** Only the three documented presets are accepted; anything else falls back to all loaded floors. */
    public static int normalizeLayerMode(int value){
        return value == 1 || value == 2 ? value : 0;
    }

    /** 键名双向重映射: toCode=true 存盘前 (语义→中性码), false 读盘后 (中性码→语义)。 */
    private static Properties mapConfigKeys(Properties in, boolean toCode) {
        java.util.Map<String, String> map = toCode ? CONFIG_KEY_CODES : CONFIG_CODE_TO_KEY;
        Properties out = new Properties();
        for (String name : in.stringPropertyNames()) {
            String mapped = map.get(name);
            out.setProperty(mapped != null ? mapped : name, in.getProperty(name));
        }
        return out;
    }

    public void saveConfig(String var1) {
        String var2 = new File(configDir(), var1 + ".properties").getPath();
        Properties var3 = new Properties();
        var3.setProperty("mainUIAccentColor", ColorUtils.colorToString(this.mainUIAccentColor));
        var3.setProperty("vehiclesUIColor", ColorUtils.colorToString(this.vehiclesUIColor));
        var3.setProperty("zombiesUIColor", ColorUtils.colorToString(this.zombiesUIColor));
        var3.setProperty("playersUIColor", ColorUtils.colorToString(this.playersUIColor));
        var3.setProperty("animalsUIColor", ColorUtils.colorToString(this.animalsUIColor));
        var3.setProperty("isPlayerInSafeTeleported", Boolean.toString(this.isPlayerInSafeTeleported));
        var3.setProperty("isMultiHitZombies", Boolean.toString(this.isMultiHitZombies));
        var3.setProperty("isExtraDamage", Boolean.toString(this.isExtraDamage));
        var3.setProperty("isTimedActionCheat", Boolean.toString(this.isTimedActionCheat));
        var3.setProperty("isEnableGodMode", Boolean.toString(this.isEnableGodMode));
        var3.setProperty("isEnableNoclip", Boolean.toString(this.isEnableNoclip));
        var3.setProperty("isEnableInvisible", Boolean.toString(this.isEnableInvisible));
        var3.setProperty("isEnableNightVision", Boolean.toString(this.isEnableNightVision));
        var3.setProperty("isZombieDontAttack", Boolean.toString(this.isZombieDontAttack));
        var3.setProperty("isHeadshotOnly", Boolean.toString(this.isHeadshotOnly));
        var3.setProperty("isAlwaysHit", Boolean.toString(this.isAlwaysHit));
        var3.setProperty("isSuperMultiHit", Boolean.toString(this.isSuperMultiHit));
        var3.setProperty("superMultiHitCount", Integer.toString(this.superMultiHitCount));
        var3.setProperty("isBypassDebugMode", Boolean.toString(this.isBypassDebugMode));
        var3.setProperty("isUnlimitedCarry", Boolean.toString(this.isUnlimitedCarry));
        var3.setProperty("isConnectFlags", Boolean.toString(this.isConnectFlags));
        var3.setProperty("isUnlimitedEndurance", Boolean.toString(this.isUnlimitedEndurance));
        var3.setProperty("isCritMax", Boolean.toString(this.isCritMax));
        var3.setProperty("combatSpeedMultiplier", Float.toString(this.combatSpeedMultiplier));
        var3.setProperty("movementSpeedMultiplier", Integer.toString(MovementSpeedPolicy.normalizePreset(this.movementSpeedMultiplier)));
        var3.setProperty("attackRangeBonus", Float.toString(this.attackRangeBonus));
        var3.setProperty("isAutoRepairItems", Boolean.toString(this.isAutoRepairItems));
        var3.setProperty("isRepairClothing", Boolean.toString(this.isRepairClothing));
        var3.setProperty("isPadClothing", Boolean.toString(this.isPadClothing));
        var3.setProperty("isBlockCompileLuaWithBadWords", Boolean.toString(LuaCompiler.getInstance().isBlockCompileLuaWithBadWords));
        var3.setProperty("isBlockCompileLuaAboutmodcore", Boolean.toString(LuaCompiler.getInstance().isBlockCompileLuaAboutmodcore));
        var3.setProperty("isBlockCompileDefaultLua", Boolean.toString(LuaCompiler.getInstance().isBlockCompileDefaultLua));
        var3.setProperty("isDisableFatigue", Boolean.toString(this.isDisableFatigue));
        var3.setProperty("isDisableHunger", Boolean.toString(this.isDisableHunger));
        var3.setProperty("isDisableThirst", Boolean.toString(this.isDisableThirst));
        var3.setProperty("isDisableDrunkenness", Boolean.toString(this.isDisableDrunkenness));
        var3.setProperty("isDisableAnger", Boolean.toString(this.isDisableAnger));
        var3.setProperty("isDisableFear", Boolean.toString(this.isDisableFear));
        var3.setProperty("isDisablePain", Boolean.toString(this.isDisablePain));
        var3.setProperty("isDisablePanic", Boolean.toString(this.isDisablePanic));
        var3.setProperty("isDisableMorale", Boolean.toString(this.isDisableMorale));
        var3.setProperty("isDisableStress", Boolean.toString(this.isDisableStress));
        var3.setProperty("isDisableSickness", Boolean.toString(this.isDisableSickness));
        var3.setProperty("isDisableStressFromCigarettes", Boolean.toString(this.isDisableStressFromCigarettes));
        var3.setProperty("isDisableSanity", Boolean.toString(this.isDisableSanity));
        var3.setProperty("isDisableBoredomLevel", Boolean.toString(this.isDisableBoredomLevel));
        var3.setProperty("isDisableUnhappynessLevel", Boolean.toString(this.isDisableUnhappynessLevel));
        var3.setProperty("isDisableWetness", Boolean.toString(this.isDisableWetness));
        var3.setProperty("isDisableInfectionLevel", Boolean.toString(this.isDisableInfectionLevel));
        var3.setProperty("isDisableFakeInfectionLevel", Boolean.toString(this.isDisableFakeInfectionLevel));
        var3.setProperty("isOptimalCalories", Boolean.toString(this.isOptimalCalories));
        var3.setProperty("isOptimalWeight", Boolean.toString(this.isOptimalWeight));
        var3.setProperty("isVisualsEnable", Boolean.toString(this.isVisualsEnable));
        var3.setProperty("isVisualsVehiclesEnable", Boolean.toString(this.isVisualsVehiclesEnable));
        var3.setProperty("isVisualsZombiesEnable", Boolean.toString(this.isVisualsZombiesEnable));
        var3.setProperty("isVisualDrawLineToZombies", Boolean.toString(this.isVisualDrawLineToZombies));
        var3.setProperty("isVisualDrawPlayerNickname", Boolean.toString(this.isVisualDrawPlayerNickname));
        var3.setProperty("isVisualDrawPlayerInfo", Boolean.toString(this.isVisualDrawPlayerInfo));
        var3.setProperty("isVisualDrawLineToVehicle", Boolean.toString(this.isVisualDrawLineToVehicle));
        var3.setProperty("isVisualDrawLineToPlayers", Boolean.toString(this.isVisualDrawLineToPlayers));
        var3.setProperty("isVisualsAnimalsEnable", Boolean.toString(this.isVisualsAnimalsEnable));
        var3.setProperty("isVisualDrawLineToAnimals", Boolean.toString(this.isVisualDrawLineToAnimals));
        var3.setProperty("isVisualsTrailersEnable", Boolean.toString(this.isVisualsTrailersEnable));
        var3.setProperty("animalSpeciesFilter", this.animalSpeciesFilter == null ? "" : this.animalSpeciesFilter);
        var3.setProperty("isAnimalSpeciesAll", Boolean.toString(this.isAnimalSpeciesAll));
        var3.setProperty("watchlist", this.watchlist == null ? "" : this.watchlist);
        var3.setProperty("furnitureWatchlist", this.furnitureWatchlist);
        var3.setProperty("furnitureScanLayerMode", Integer.toString(this.furnitureScanLayerMode));
        var3.setProperty("vehicleWatchlist", this.vehicleWatchlist == null ? "" : this.vehicleWatchlist);
        var3.setProperty("vehicleScanLayerMode", Integer.toString(this.vehicleScanLayerMode));
        var3.setProperty("isVisualEnable360Vision", Boolean.toString(this.isVisualEnable360Vision));
        var3.setProperty("isMapDrawLocalPlayer", Boolean.toString(this.isMapDrawLocalPlayer));
        var3.setProperty("isMapDrawAllPlayers", Boolean.toString(this.isMapDrawAllPlayers));
        var3.setProperty("isMapDrawVehicles", Boolean.toString(this.isMapDrawVehicles));
        var3.setProperty("isMapDrawZombies", Boolean.toString(this.isMapDrawZombies));
        var3.setProperty("isMapDrawItems", Boolean.toString(this.isMapDrawItems));
        var3.setProperty("itemScanLayerMode", Integer.toString(this.itemScanLayerMode));
        var3.setProperty("isMinimapOpen", Boolean.toString(this.isMinimapOpen));
        var3.setProperty("minimapPosX", Float.toString(this.minimapPosX));
        var3.setProperty("minimapPosY", Float.toString(this.minimapPosY));
        var3.setProperty("mainPanelPosX", Float.toString(this.mainPanelPosX));
        var3.setProperty("mainPanelPosY", Float.toString(this.mainPanelPosY));
        var3.setProperty("isNoJam", Boolean.toString(this.isNoJam));
        var3.setProperty("isShootThroughWindow", Boolean.toString(this.isShootThroughWindow));
        var3.setProperty("isNoMuscleStrain", Boolean.toString(this.isNoMuscleStrain));
        var3.setProperty("isCharCreateAllTraits", Boolean.toString(this.isCharCreateAllTraits));
        var3.setProperty("isCharCreateMaxSkills", Boolean.toString(this.isCharCreateMaxSkills));
        var3.setProperty("isCharCreateAllClothes", Boolean.toString(this.isCharCreateAllClothes));
        StringBuilder ctSb = new StringBuilder();
        for (String t : this.charCreateCustomTraits) {
            if (ctSb.length() > 0) ctSb.append(',');
            ctSb.append(t);
        }
        var3.setProperty("charCreateCustomTraits", ctSb.toString());
        StringBuilder csSb = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> e : this.charCreateCustomSkillLevels.entrySet()) {
            if (csSb.length() > 0) csSb.append(',');
            csSb.append(e.getKey()).append('=').append(e.getValue());
        }
        var3.setProperty("charCreateCustomSkillLevels", csSb.toString());
        var3.setProperty("isVehicleInstantStart", Boolean.toString(this.isVehicleInstantStart));
        var3.setProperty("isFullbright", Boolean.toString(this.isFullbright));
        for (java.util.Map.Entry<String, Integer> e : this.keyBindings.entrySet()) {
            var3.setProperty("keyBind." + e.getKey(), Integer.toString(e.getValue()));
        }
        try (FileOutputStream var4 = new FileOutputStream(var2);){
            // A3: 存盘前把语义键名映射为中性码 (旧键名不再出现在任何落盘文件里)
            mapConfigKeys(var3, true).store(var4, (String)null);
            // 二百七十三: 配置一落盘就刷新密文暂存 (事件驱动, 无定时器) — 纯批处理
            // 卸载 (不经 Java) 也能保住最新配置; 几 KB 打包+AES 开销可忽略
            ConfigStash.saveSnapshot(configDir(), true);
        }
        catch (IOException var9) {
            Logger.printLog("Error while saving config: " + String.valueOf(var9));
        }
    }

    public void loadConfig(String var1) {
        String var2 = new File(configDir(), var1 + ".properties").getPath();
        Properties var3 = new Properties();
        try (FileInputStream var4 = new FileInputStream(var2);){
            var3.load(var4);
        }
        catch (IOException var9) {
            Logger.printLog("The config file was not found. Loading canceled.");
            return;
        }
        this.applyConfig(mapConfigKeys(var3, false));
    }

    /** 恢复出厂默认: 空 Properties → 所有键走缺省分支 (四色/全部开关/编译选项/建号名单) */
    public void resetConfig() {
        this.applyConfig(new Properties());
    }

    private void applyConfig(Properties var3) {
        FoodRecoveryRuntime.cancel();
        this.mainUIAccentColor = ConfigUtils.getColorFromConfig(var3, "mainUIAccentColor", new Color(72, 216, 168));
        this.vehiclesUIColor = ConfigUtils.getColorFromConfig(var3, "vehiclesUIColor", CoreAPI.defaultVehicleUIColor());
        // 2026-11-12: 旧默认紫色 (150,150,200) 不够醒目, 统一升级为亮粉色;
        // 只迁移"仍是旧默认值"的配置, 用户自定义颜色保持不变。
        if (CoreAPI.isLegacyVehicleColor(this.vehiclesUIColor)) {
            this.vehiclesUIColor = CoreAPI.defaultVehicleUIColor();
        }
        this.zombiesUIColor = ConfigUtils.getColorFromConfig(var3, "zombiesUIColor", new Color(255, 150, 100));
        this.playersUIColor = ConfigUtils.getColorFromConfig(var3, "playersUIColor", new Color(255, 50, 100));
        this.animalsUIColor = ConfigUtils.getColorFromConfig(var3, "animalsUIColor", new Color(140, 230, 140));
        this.isPlayerInSafeTeleported = ConfigUtils.getBooleanFromConfig(var3, "isPlayerInSafeTeleported", false);
        this.isMultiHitZombies = ConfigUtils.getBooleanFromConfig(var3, "isMultiHitZombies", true);
        this.isExtraDamage = ConfigUtils.getBooleanFromConfig(var3, "isExtraDamage", false);
        this.isTimedActionCheat = ConfigUtils.getBooleanFromConfig(var3, "isTimedActionCheat", false);
        this.isEnableGodMode = ConfigUtils.getBooleanFromConfig(var3, "isEnableGodMode", false);
        this.isEnableNoclip = ConfigUtils.getBooleanFromConfig(var3, "isEnableNoclip", false);
        this.isEnableInvisible = ConfigUtils.getBooleanFromConfig(var3, "isEnableInvisible", false);
        this.isEnableNightVision = ConfigUtils.getBooleanFromConfig(var3, "isEnableNightVision", false);
        this.isZombieDontAttack = ConfigUtils.getBooleanFromConfig(var3, "isZombieDontAttack", false);
        this.isHeadshotOnly = ConfigUtils.getBooleanFromConfig(var3, "isHeadshotOnly", false);
        this.isAlwaysHit = ConfigUtils.getBooleanFromConfig(var3, "isAlwaysHit", false);
        this.isSuperMultiHit = ConfigUtils.getBooleanFromConfig(var3, "isSuperMultiHit", false);
        this.superMultiHitCount = ConfigUtils.getIntFromConfig(var3, "superMultiHitCount", 10);
        this.isBypassDebugMode = ConfigUtils.getBooleanFromConfig(var3, "isBypassDebugMode", false);
        this.isUnlimitedCarry = ConfigUtils.getBooleanFromConfig(var3, "isUnlimitedCarry", false);
        this.isConnectFlags = ConfigUtils.getBooleanFromConfig(var3, "isConnectFlags", false);
        this.isUnlimitedEndurance = ConfigUtils.getBooleanFromConfig(var3, "isUnlimitedEndurance", false);
        this.isCritMax = ConfigUtils.getBooleanFromConfig(var3, "isCritMax", false);
        this.combatSpeedMultiplier = ConfigUtils.getFloatFromConfig(var3, "combatSpeedMultiplier", 1.0f);
        this.movementSpeedMultiplier = MovementSpeedPolicy.normalizePreset(
                ConfigUtils.getIntFromConfig(var3, "movementSpeedMultiplier", 1));
        this.attackRangeBonus = ConfigUtils.getFloatFromConfig(var3, "attackRangeBonus", 0.0f);
        this.isAutoRepairItems = ConfigUtils.getBooleanFromConfig(var3, "isAutoRepairItems", false);
        this.isRepairClothing = ConfigUtils.getBooleanFromConfig(var3, "isRepairClothing", false);
        this.isPadClothing = ConfigUtils.getBooleanFromConfig(var3, "isPadClothing", false);
        LuaCompiler.getInstance().isBlockCompileLuaWithBadWords = ConfigUtils.getBooleanFromConfig(var3, "isBlockCompileLuaWithBadWords", false);
        LuaCompiler.getInstance().isBlockCompileLuaAboutmodcore = ConfigUtils.getBooleanFromConfig(var3, "isBlockCompileLuaAboutmodcore", false);
        LuaCompiler.getInstance().isBlockCompileDefaultLua = ConfigUtils.getBooleanFromConfig(var3, "isBlockCompileDefaultLua", false);
        this.isDisableFatigue = ConfigUtils.getBooleanFromConfig(var3, "isDisableFatigue", false);
        this.isDisableHunger = ConfigUtils.getBooleanFromConfig(var3, "isDisableHunger", false);
        this.isDisableThirst = ConfigUtils.getBooleanFromConfig(var3, "isDisableThirst", false);
        this.isDisableDrunkenness = ConfigUtils.getBooleanFromConfig(var3, "isDisableDrunkenness", false);
        this.isDisableAnger = ConfigUtils.getBooleanFromConfig(var3, "isDisableAnger", false);
        this.isDisableFear = ConfigUtils.getBooleanFromConfig(var3, "isDisableFear", false);
        this.isDisablePain = ConfigUtils.getBooleanFromConfig(var3, "isDisablePain", false);
        this.isDisablePanic = ConfigUtils.getBooleanFromConfig(var3, "isDisablePanic", false);
        this.isDisableMorale = ConfigUtils.getBooleanFromConfig(var3, "isDisableMorale", false);
        this.isDisableStress = ConfigUtils.getBooleanFromConfig(var3, "isDisableStress", false);
        this.isDisableSickness = ConfigUtils.getBooleanFromConfig(var3, "isDisableSickness", false);
        this.isDisableStressFromCigarettes = ConfigUtils.getBooleanFromConfig(var3, "isDisableStressFromCigarettes", false);
        this.isDisableSanity = ConfigUtils.getBooleanFromConfig(var3, "isDisableSanity", false);
        this.isDisableBoredomLevel = ConfigUtils.getBooleanFromConfig(var3, "isDisableBoredomLevel", false);
        this.isDisableUnhappynessLevel = ConfigUtils.getBooleanFromConfig(var3, "isDisableUnhappynessLevel", false);
        this.isDisableWetness = ConfigUtils.getBooleanFromConfig(var3, "isDisableWetness", false);
        this.isDisableInfectionLevel = ConfigUtils.getBooleanFromConfig(var3, "isDisableInfectionLevel", false);
        this.isDisableFakeInfectionLevel = ConfigUtils.getBooleanFromConfig(var3, "isDisableFakeInfectionLevel", false);
        this.isOptimalCalories = ConfigUtils.getBooleanFromConfig(var3, "isOptimalCalories", false);
        this.isOptimalWeight = ConfigUtils.getBooleanFromConfig(var3, "isOptimalWeight", false);
        this.isVisualsEnable = ConfigUtils.getBooleanFromConfig(var3, "isVisualsEnable", true);
        this.isVisualsVehiclesEnable = ConfigUtils.getBooleanFromConfig(var3, "isVisualsVehiclesEnable", false);
        this.isVisualsZombiesEnable = ConfigUtils.getBooleanFromConfig(var3, "isVisualsZombiesEnable", false);
        this.isVisualDrawLineToZombies = ConfigUtils.getBooleanFromConfig(var3, "isVisualDrawLineToZombies", false);
        this.isVisualDrawPlayerNickname = ConfigUtils.getBooleanFromConfig(var3, "isVisualDrawPlayerNickname", false);
        this.isVisualDrawPlayerInfo = ConfigUtils.getBooleanFromConfig(var3, "isVisualDrawPlayerInfo", false);
        this.isVisualDrawLineToVehicle = ConfigUtils.getBooleanFromConfig(var3, "isVisualDrawLineToVehicle", false);
        this.isVisualDrawLineToPlayers = ConfigUtils.getBooleanFromConfig(var3, "isVisualDrawLineToPlayers", false);
        this.isVisualsAnimalsEnable = ConfigUtils.getBooleanFromConfig(var3, "isVisualsAnimalsEnable", false);
        this.isVisualDrawLineToAnimals = ConfigUtils.getBooleanFromConfig(var3, "isVisualDrawLineToAnimals", false);
        this.isVisualsTrailersEnable = ConfigUtils.getBooleanFromConfig(var3, "isVisualsTrailersEnable", false);
        this.animalSpeciesFilter = CoreAPI.normalizeAnimalSpeciesFilter(
                ConfigUtils.getStringFromConfig(var3, "animalSpeciesFilter", ""));
        if (var3.containsKey("isAnimalSpeciesAll")) {
            this.isAnimalSpeciesAll = ConfigUtils.getBooleanFromConfig(var3, "isAnimalSpeciesAll", true);
        }
        else {
            // 旧版单选配置兼容: k84 为空串 = 全部; 有 id = 只显示该物种
            this.isAnimalSpeciesAll = this.animalSpeciesFilter.isEmpty();
        }
        this.isVisualEnable360Vision = ConfigUtils.getBooleanFromConfig(var3, "isVisualEnable360Vision", true);
        this.watchlist = CoreAPI.normalizeWatchlist(ConfigUtils.getStringFromConfig(var3, "watchlist", ""));
        this.furnitureWatchlist = CoreAPI.normalizeWatchlist(ConfigUtils.getStringFromConfig(var3, "furnitureWatchlist", ""));
        int furnitureLayer = ConfigUtils.getIntFromConfig(var3, "furnitureScanLayerMode", 2);
        this.furnitureScanLayerMode = furnitureLayer >= 0 && furnitureLayer <= 2 ? furnitureLayer : 2;
        this.vehicleWatchlist = CoreAPI.normalizeWatchlist(ConfigUtils.getStringFromConfig(var3, "vehicleWatchlist", ""));
        this.vehicleScanLayerMode = normalizeLayerMode(ConfigUtils.getIntFromConfig(var3, "vehicleScanLayerMode", 0));
        this.isMapDrawLocalPlayer = ConfigUtils.getBooleanFromConfig(var3, "isMapDrawLocalPlayer", true);
        this.isMapDrawAllPlayers = ConfigUtils.getBooleanFromConfig(var3, "isMapDrawAllPlayers", false);
        this.isMapDrawVehicles = ConfigUtils.getBooleanFromConfig(var3, "isMapDrawVehicles", false);
        this.isMapDrawZombies = ConfigUtils.getBooleanFromConfig(var3, "isMapDrawZombies", false);
        this.isMapDrawItems = ConfigUtils.getBooleanFromConfig(var3, "isMapDrawItems", false);
        this.itemScanLayerMode = normalizeLayerMode(ConfigUtils.getIntFromConfig(var3, "itemScanLayerMode", 0));
        this.isMinimapOpen = ConfigUtils.getBooleanFromConfig(var3, "isMinimapOpen", false);
        this.minimapPosX = ConfigUtils.getFloatFromConfig(var3, "minimapPosX", -1.0f);
        this.minimapPosY = ConfigUtils.getFloatFromConfig(var3, "minimapPosY", -1.0f);
        this.mainPanelPosX = ConfigUtils.getFloatFromConfig(var3, "mainPanelPosX", -1.0f);
        this.mainPanelPosY = ConfigUtils.getFloatFromConfig(var3, "mainPanelPosY", -1.0f);
        this.isNoJam = ConfigUtils.getBooleanFromConfig(var3, "isNoJam", false);
        this.isShootThroughWindow = ConfigUtils.getBooleanFromConfig(var3, "isShootThroughWindow", false);
        this.isNoMuscleStrain = ConfigUtils.getBooleanFromConfig(var3, "isNoMuscleStrain", false);
        this.isCharCreateAllTraits = ConfigUtils.getBooleanFromConfig(var3, "isCharCreateAllTraits", false);
        this.isCharCreateMaxSkills = ConfigUtils.getBooleanFromConfig(var3, "isCharCreateMaxSkills", false);
        this.isCharCreateAllClothes = ConfigUtils.getBooleanFromConfig(var3, "isCharCreateAllClothes", false);
        this.charCreateCustomTraits.clear();
        String ctStr = ConfigUtils.getStringFromConfig(var3, "charCreateCustomTraits", "");
        if (ctStr != null && !ctStr.isEmpty()) {
            for (String t : ctStr.split(",")) {
                if (!t.isEmpty() && !this.charCreateCustomTraits.contains(t)) this.charCreateCustomTraits.add(t);
            }
        }
        this.charCreateCustomSkillLevels.clear();
        String csStr = ConfigUtils.getStringFromConfig(var3, "charCreateCustomSkillLevels", "");
        if (csStr != null && !csStr.isEmpty()) {
            for (String pair : csStr.split(",")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    try {
                        this.charCreateCustomSkillLevels.put(pair.substring(0, eq),
                            Integer.valueOf(pair.substring(eq + 1)));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        this.isVehicleInstantStart = ConfigUtils.getBooleanFromConfig(var3, "isVehicleInstantStart", false);
        this.isFullbright = ConfigUtils.getBooleanFromConfig(var3, "isFullbright", false);
        for (java.util.Map.Entry<String, Integer> d : DEFAULT_KEY_BINDS.entrySet()) {
            this.keyBindings.put(d.getKey(), ConfigUtils.getIntFromConfig(var3, "keyBind." + d.getKey(), d.getValue()));
        }
    }

    private void initStartupConfig() {
        File startupFile = new File(configDir(), "startup.properties");
        if (!startupFile.exists()) {
            this.mainUIAccentColor = new Color(72, 216, 168);
            this.vehiclesUIColor = CoreAPI.defaultVehicleUIColor();
            this.zombiesUIColor = new Color(255, 150, 100);
            this.playersUIColor = new Color(255, 50, 100);
            this.animalsUIColor = new Color(140, 230, 140);
            this.saveConfig("startup");
        }
        Properties var1 = new Properties();
        try (FileInputStream var2 = new FileInputStream(startupFile);){
            var1.load(var2);
        }
        catch (IOException var7) {
            Logger.printLog("Startup file not found. Loading default settings.");
        }
        // A3 (2026-09-13): 启动读取统一走 applyConfig + 键名逆映射 (原先此处是 applyConfig 的
        // 100 行手抄副本, 已与主复制体产生过键重复漂移, 一并消除)
        this.applyConfig(mapConfigKeys(var1, false));
    }

    public CoreAPI() {
        this.initStartupConfig();
        EventSubscriber.register(this);
    }

    @LuaEvents(value={@SubscribeLuaEvent(eventName="OnResetLua"), @SubscribeLuaEvent(eventName="OnMainMenuEnter")})
    public void loadAPI() {
        Logger.printLog("Loading CoreAPI...");
        // 二百七十三: 会话边界 (退回主菜单/lua 重置) 兜底刷新密文暂存 — 覆盖未挂
        // 钩的写入点; 只要回过一次主菜单, 暂存即最新。异常在 saveSnapshot 内部吞掉
        ConfigStash.saveSnapshot(configDir(), true);
        // L1 修正: 捕获窗 2 — 全部 expose* 注入的方法名
        PrivateGlobals.beginCapture();
        if (this.exposer != null) {
            this.exposer.destroy();
        }
        this.exposer = new SafeExposer(this, LuaManager.converterManager, (Platform)LuaManager.platform, LuaManager.env);
        this.exposer.exposeAPI(this.createProtectedMethods());
        this.exposer.exposeServerSyncBlocker();
            this.exposer.exposeFishingSpawn();
            this.exposer.exposeCorpseSpawn();
            // 一百九十 万象天引: B 聚集原语
            this.exposer.exposeZombieGather();
            this.exposer.exposeRadioXp();
            this.exposer.exposeRateLimiter();
            this.exposer.exposeWorldRef();
            // E2 (2026-09-14 八十八): 渲染层拾取 (pickObjectAt/pickObjectInfoAt)
            this.exposer.exposeMousePick();
            // A2 (2026-09-14 八十九): 原版计时动作精确回执 (timedActionState)
            this.exposer.exposeTimedActionReceipt();
            // C3 探针 (2026-09-14 九十一): 载具原生体读数/跳步 (vehicleNativeProbeRead/vehicleNativeHop)
            this.exposer.exposeVehicleTeleport();
            // 任意钥匙点火: 服务端点火口注入 + startEngine
            this.exposer.exposeVehicleIgnition();
            // 载具修理链路: 拆/装网络动作 + 物品耐久同步
            this.exposer.exposeVehicleRepair();
        this.exposer.exposeChat();
        this.exposer.exposeRecipes();
        // 穿戴生成 (2026-11-07): SyncClothing 造物 + 食物临时压重 + 换装掉落
        this.exposer.exposeWornSpawn();
        this.exposer.exposeModScan();
        this.exposer.exposeRenderingAPI();
        // 探鱼雷达取数桥 (2026-10-18, 两阶段 fishRadarScanBegin/Finish)
        this.exposer.exposeFishRadar();
        this.exposer.exposeItemScanAPI();
        // 载具追踪取数桥 (2026-12-07): 已加载载具按车型聚合 + 目标位置
        this.exposer.exposeVehicleTrack();
        this.exposer.exposeAutoDrive();
        PrivateGlobals.endCapture();
    }

    private SafeEtherLuaMethods createProtectedMethods() {
        return new SafeEtherLuaMethods(this);
    }

    public void resetWeaponsStats() {
        ArrayList var2;
        IsoPlayer var1 = IsoPlayer.getInstance();
        if (var1 != null && (var2 = var1.getInventory().getItems()) != null && !var2.isEmpty()) {
            Iterator var3 = var2.iterator();
            while (true) {
                String var6;
                if (!var3.hasNext()) {
                    return;
                }
                InventoryItem var4 = (InventoryItem)var3.next();
                if (!(var4 instanceof HandWeapon)) continue;
                HandWeapon var5 = (HandWeapon)var4;
                if (!var4.getStringItemType().equals("RangedWeapon") && !var4.getStringItemType().equals("MeleeWeapon") || !this.originalWeaponStats.containsKey(var6 = var5.getFullType())) continue;
                float[] var7 = this.originalWeaponStats.get(var6);
                // 一百八十四: 快照面裁剪到伤害三件套 —— maxRange 回写曾把"补丁后的
                // getMaxRange (字段+攻击距离加成)"烤进武器字段, 造成加成永久残留
                // (重置不回去/滑块无效); 其余四项本就是 no-op (一百零三), 一并移除。
                var5.setExtraDamage(var7[0]);
                var5.setMaxDamage(var7[1]);
                var5.setMinDamage(var7[2]);
            }
        }
    }

    /**
     * 一百八十四: 攻击距离"字段重建" —— 把背包内全部武器的 maxRange 字段洗回
     * "脚本值 + Σ已挂配件"的原版等价值。历史污染源: 秒杀快照/回写曾读补丁后的
     * getMaxRange (字段+加成) 再回写; attach/detachWeaponPart 的
     * setMaxRange(getMaxRange() ± part.getMaxRange()) 同构烤入。本方法只依赖
     * 未被补丁的 Item.getMaxRange / WeaponPart.getMaxRange, 结果与 vanilla
     * 配件叠加公式精确等价。纯本地字段写, 零上行 (SyncItemFields 不携带 maxRange)。
     * 调用点: setAttackRangeBonus 每次应用/重置都重建, 保证加成底数恒为干净脚本值。
     */
    public void rebuildWeaponMaxRange() {
        IsoPlayer player = IsoPlayer.getInstance();
        if (player == null) {
            return;
        }
        ArrayList<InventoryItem> items = player.getInventory().getItems();
        if (items == null || items.isEmpty()) {
            return;
        }
        for (InventoryItem item : items) {
            if (!(item instanceof HandWeapon)) {
                continue;
            }
            HandWeapon weapon = (HandWeapon)item;
            zombie.scripting.objects.Item script = weapon.getScriptItem();
            if (script == null) {
                continue;
            }
            float base = script.getMaxRange();
            java.util.List<zombie.inventory.types.WeaponPart> parts = weapon.getAllWeaponParts();
            if (parts != null) {
                for (zombie.inventory.types.WeaponPart part : parts) {
                    if (part != null) {
                        base += part.getMaxRange();
                    }
                }
            }
            weapon.setMaxRange(base);
        }
    }

    // 2026-11-11: 单人「设置弹药数 / 自动刷」面板入口已移除, 对应 farm 方法与
    // ammoFarmCount 配置一并退休; k20 空号禁止复用。

    /** 二百七十七 (J6): MultiHitZombies 选项引用缓存 (见 updateLocalPlayerFeatures)。 */
    private SandboxOptions.SandboxOption multiHitOption;

    private void updateLocalPlayerFeatures() {
        ArrayList<InventoryItem> var7;
        HandWeapon var3;
        IsoPlayer var1 = IsoPlayer.getInstance();
        if (var1 == null) {
            return;
        }
        InventoryItem var2 = var1.getPrimaryHandItem();
        if (this.isExtraDamage && var2 != null && (var2.getStringItemType().equals("RangedWeapon") || var2.getStringItemType().equals("MeleeWeapon")) && var2 instanceof HandWeapon) {
            var3 = (HandWeapon)var2;
            String var4 = var3.getFullType();
            if (!this.originalWeaponStats.containsKey(var4)) {
                // 一百八十四: 快照只存伤害三件套 —— 快照发生在补丁生效期间, 读
                // getMaxRange 会读到"字段+攻击距离加成", 回写即把加成烤进字段
                // (attachWeaponPart 的 ±part.getMaxRange() 同构烤入, 由
                // rebuildWeaponMaxRange 在重置攻击距离时统一洗回脚本值)。
                this.originalWeaponStats.put(var4, new float[]{var3.getExtraDamage(), var3.getMaxDamage(), var3.getMinDamage()});
            }
            // 秒杀只踩伤害三件套 (extraDamage/max/min): 必死能力 = 本地百万伤害 + 命中包
            // Hit.set 钳 ≤100 (覆盖原版任何僵尸血量), 与射程无关。不再踩 maxRange/minRange/
            // hitChance/criticalDamageMultiplier —— MP 下服务器用自身武器数据校验命中距离
            // (AntiCheatHitWeapon: distance-5 > maxRange 拒收并计可疑计数), 客户端踩大射程
            // 只会让越界包被拒; 交战范围回归武器脚本值, 按构造落在服务器包络内。
            var3.setExtraDamage(100000.0f);
            var3.setMaxDamage(1000000.0f);
            var3.setMinDamage(1000000.0f);
        }
        // 二百七十七 (J6): 选项引用缓存 — 原每帧 getOptionByName 按名查表
        if (this.multiHitOption == null) {
            this.multiHitOption = SandboxOptions.instance.getOptionByName("MultiHitZombies");
        }
        if (this.multiHitOption != null
                && Boolean.TRUE.equals(this.multiHitOption.asConfigOption().getValueAsObject()) != this.isMultiHitZombies) {
            SandboxOptions.instance.set("MultiHitZombies", (Object)this.isMultiHitZombies);
        }
        if (var1.isTimedActionInstantCheat() != this.isTimedActionCheat) {
            var1.setTimedActionInstantCheat(this.isTimedActionCheat);
        }
        if (var1.isWearingNightVisionGoggles() != this.isEnableNightVision) {
            var1.setWearingNightVisionGoggles(this.isEnableNightVision);
        }
        // Fullbright (功能9): 渲染取值改写由 GamePatcher.patchFullbright 三处注入完成
        // (getVertLight 返白 + cacheLightInfo 白化 + updateRenderSettings 夜色清零)。
        // 这里只处理切换边沿的配套动作:
        //  · 视野锥出锥黑幕是独立 overlay (PerformanceSettings.viewConeOpacity, 官方
        //    选项 0-5 默认 3), 开启置 0、关闭还原进入时的值;
        //  · chunk FBO 纹理有缓存 (fboRenderChunk 默认开), 仅在 native 光照值变化时才
        //    重画 —— 调 LightingJNI.buildingsChanged() 强制全量失效, 否则开关切换后已
        //    缓存的暗块/亮块不会刷新。
        if (this.isFullbright != this.fullbrightApplied) {
            this.fullbrightApplied = this.isFullbright;
            if (this.isFullbright) {
                this.fullbrightSavedViewConeOpacity = PerformanceSettings.viewConeOpacity;
                PerformanceSettings.viewConeOpacity = 0;
            }
            else {
                PerformanceSettings.viewConeOpacity = this.fullbrightSavedViewConeOpacity;
            }
            LightingJNI.buildingsChanged();
        }
        // 一百九十五 连接期授权 (⑩ 回退拆分, 恢复组合单开关 — 同时授予上帝+隐身):
        // 开启时本地强制同步 (双参 forced 版绕 Role 能力位门, 服务端已在握手期接受 bit0/bit2),
        // 跳过下方 SP 单参路径 (其被 Role 门强制 false, 会与本 forced 同步打架); 中途关 = 本地
        // 立刻停, 服务端位保持到重连。
        if (this.isConnectFlags) {
            var1.setGodMod(true, true);
            var1.setInvisible(true, true);
        } else {
            if (var1.isGodMod() != this.isEnableGodMode) {
                var1.setGodMod(this.isEnableGodMode);
            }
            // 一百九十七 修: 旧代码只置 true 从不清 invisible — 连接期授权关闭后
            // 本地 invisible 残留, 随下次 ConnectPacket 重上传 (服务端残留来源之一)。
            // 改为按 SP 开关显式同步 (off → setInvisible(false), false 不触发能力门)。
            if (var1.isInvisible() != this.isEnableInvisible) {
                var1.setInvisible(this.isEnableInvisible);
            }
        }
        if (this.isEnableNoclip) {
            var1.setNoClip(true);
        }
        // 僵尸不攻击玩家: 不再走 vanilla setZombiesDontAttack —— 该 setter 被 Role.hasCapability
        // 门禁 (单人需 Core.debug 才放行, 否则强制 false), 是"单人下必须先开解锁调试权限才生效"的
        // 根因, 且关调试会连带触发 Core.debug 运行时切换导致重启。改由 GamePatcher 注入
        // IsoZombie.getShouldAttack (攻击唯一裁决门) 拦截本机玩家, SP/MP 通用、无需调试、无重启。
        // 参见 GamePatcher.patchZombieShouldAttack。
        // 2026-11-11: 提高枪械射速 (isNoRecoil) 与无限弹药 (isUnlimitedAmmo) 已按用户要求弃用,
        // 相关每帧踩值/发包与配置字段一并移除; k10/k19 空号禁止复用。
        if (this.isUnlimitedCondition && var2 != null) {
            if (var2.getHaveBeenRepaired() > 1) {
                var2.setHaveBeenRepaired(1);
            }
            // 头部状况(Attribute.HeadCondition, 斧/锤类第二耐久条)与 condition 独立存储:
            // 归零时 vanilla 级联 setCondition(0) 报废武器, 且原版全 jar 无任何恢复途径
            // (只有生成/合成/管理员面板会写该字段); 服务端每命中独立 roll 掉头
            // (headConditionCheck), 与握柄耐久同款 last-writer-wins 拉回。
            // setHeadCondition 对无头部耐久物品内部直接 return, 设 max 不触发归零级联(仅 ≤0 级联)。
            boolean headRestored = var2.hasHeadCondition() && var2.getHeadCondition() != var2.getHeadConditionMax();
            if (headRestored) {
                var2.setHeadCondition(var2.getHeadConditionMax());
            }
            // 发包触发必须纳入头部变化: 纯掉头不掉柄时 condition 恒满, 只看 condition 会漏发,
            // 多人下头部修复不生效(SyncItemFields 两端都携带 headCondition, 服务端零校验采纳)
            if (headRestored || var2.getCondition() != var2.getConditionMax() || var2.getHaveBeenRepaired() > 1) {
                var2.setCondition(var2.getConditionMax());
                var2.syncItemFields();
            }
        }
        // 无卡壳: 二百一十六 起改为读取点补丁 (NoJamPatch → HandWeapon.getJamGunChance()/isJammed()
        // 头部注入), 原每帧踩值块与记账字段 (jamStompedWeapon/jamStompedOriginalChance) 随之下线。
        // 原因: ①服务端每次开枪会在自己副本上掷卡壳并经 syncHandWeaponFields 广播回来, 踩值
        // 存在 ≤1 帧窗口 (撞上的开枪被 canShoot 吞掉) —— 读点从根上吞掉一切来源的"已卡壳";
        // ②消每帧足迹与记账逻辑。详见 NoJamPatch 文件头。
        // 一百八十四: 原"一包三用"上行 (PlayerDamagePacket 携带 maxWeight/BodyDamage
        // 让服务端 parse 直采) 已随游戏 4a0e9546ec 将该包改为纯服务端→客户端
        // (handlingType 3→2, onServerPacket 的 (handlingType&1)!=0 门控静默丢弃
        // 客户端上行) 而整体失效 —— 包照发但服务端连 parse 都不做, 纯噪声, 整块移除。
        // 各功能的客户端本地踩值不受影响; 服务端副本一致性替代方案见
        // analysis/红队方法论与早期功能条目(2026-08-19-已实施-索引).md 文末
        // 2026-10-01 执行记录 (ClientCommand onHealthCheatCurrentPlayer)。
        if (this.isUnlimitedCarry || this.isNoMuscleStrain
                || this.isUnlimitedCondition || this.isUnlimitedEndurance) {
            // 一百二十二 (掉血根治, 用户实测驱动): 机制 = 稳定版 (git 仓库, 用户实测不掉血的
            // 那版) 原样 —— **分子侧清零** (GamePatcher 的 getCapacityWeight/getContentsWeight
            // 头部注入在开关开时直接 return 0.0f) + maxWeight 读取点。
            // 一百九十一: 原"本地踩值 maxWeight=10000"退役 —— 字段被 服务端 PlayerDamagePacket
            // 推回 (纯下行, parse 无条件覆盖) 与 vanilla BodyDamage 自重算 双源竞态覆盖,
            // 用户实测"时不时被回退"; 改为 GamePatcher 里 MaxWeightPatch 对 getMaxWeight()
            // 的读取点重写 (与耐力 Stats.get 同构), 本处仅保留 无拉伤 的 stiffness 踩值。
            // 教训 (历史): 一百一十七 的"根背包容量重写"与 一百二十一 的"getMaxWeight 读取点重写"
            // 都是分母侧改写, 而分子清零本来一直在 → 掉血与这两者无关 (当时误判, 已回退);
            // 掉血的真实来源仍待定案, 见 analysis/服务器类目 的留档。
            // 无限耐力 stomp 已统一到 onTickUpdate (一百三十五 去重: 本处原为重复实现)
            if (this.isNoMuscleStrain) {
                ArrayList<BodyPart> bodyParts = var1.getBodyDamage().getBodyParts();
                for (int bodyIndex = 0; bodyIndex < bodyParts.size(); ++bodyIndex) {
                    BodyPart bodyPart = bodyParts.get(bodyIndex);
                    if (bodyPart.getStiffness() > 0.0f) {
                        bodyPart.setStiffness(0.0f);
                    }
                }
            }
        }
        // 自动修理背包物品 / 修复身上衣物: 本地修复 + 变化时 SyncItemFields 上行(多人化, 2026-08-28)。
        // 服务端 processMaintenanceCheck 每次近战命中 roll 扣耐久(服务端专属), 下行推回;
        // 此处检测 condition 变化即拉满并上行覆盖(last-writer-wins, 与手持无限耐久同款)。
        // 包为裸网络包不走 ClientCommand 通道 → 零 cmd 日志; 背包物品不广播他人
        // (SyncItemFieldsPacket:520 仅地面容器转发) —— 详见 analysis/物品字段锁定链-分析(已实施完成).md。
        // 锋利度: 上行锁不了(processServer 不应用 sharpness)也无须锁 —— 伤害在客户端
        // 计算后随命中包上传, AC 只校验 damage<=100; 本地 applyMaxSharpness 拉满即可
        // (上限=condition/conditionMax, 先修耐久再拉锋利正好吃到满上限)。
        // 修复身上衣物(isRepairClothing)独立开关: 仅对 Clothing, 清两层 ——
        // ① 渲染层 ItemVisual(血污/污渍/破洞/补丁); ② 标量层 dirtyness/bloodLevel
        // (tooltip "肮脏的/血淋淋的"前缀读的就是标量, Clothing.java:370-377 isDirty>15/isBloody>25;
        // vanilla 洗衣 ISWashClothing.lua:136-156 也是两层都清)。
        // 多人通道: ① 渲染层+耐久随 SyncItemFields itemVisual/patches 上行(服务端 processClothing
        // copyBlood/copyDirt/copyHoles 全盘采纳); ② 标量层 SyncItemFields 不带 Clothing 分支 →
        // 改用 SyncVisualsPacket: 服务端 parse(:93-104) 零校验采纳 visual+标量+condition
        // (setConditionNoSound), processServer 再广播周围玩家 —— 变化帧一次上行即全图生效。
        // 注意 SyncVisuals 只覆盖穿戴中衣物(wornItems), 背包未穿戴衣物的标量不进该包(已知边界)。
        if ((this.isAutoRepairItems || this.isRepairClothing) && (var7 = var1.getInventory().getItems()) != null && !var7.isEmpty()) {
            boolean anyClothingChanged = false;
            for (InventoryItem var5 : var7) {                if (var5 == null) continue;
                // 车辆修理正在占用该零件: 在本流程完成归属确认前不改其耐久, 避免与本条
                // 自动修复互相覆盖 (用户开关不变, 其它物品照常处理)。
                if (VehicleRepairAPI.isItemReserved(var5)) continue;
                boolean isClothingTarget = this.isRepairClothing && var5 instanceof Clothing && var5.getVisual() instanceof ItemVisual;
                boolean conditionChanged = (this.isAutoRepairItems || isClothingTarget) && var5.getCondition() != var5.getConditionMax();
                // 头部状况(斧/锤类第二耐久条)与 condition 独立: 归零时 vanilla 级联 setCondition(0)
                // 报废武器, 原版无任何恢复途径; 服务端每命中独立 roll 掉头, last-writer-wins 拉回
                boolean headChanged = this.isAutoRepairItems && var5.hasHeadCondition() && var5.getHeadCondition() != var5.getHeadConditionMax();
                if (this.isAutoRepairItems) {
                    if (var5.isBroken()) {
                        var5.setBroken(false);
                    }
                    // 先判后写: 四个 setter 已反编译核实为纯字段赋值 (setBroken(false) 不走 onBreak 分支),
                    // 此块每渲染 tick 对全背包执行, 跳过等值写省掉无谓调用
                    if (var5.getHaveBeenRepaired() != 1) {
                        var5.setHaveBeenRepaired(1);
                    }
                    if (var5.isWet()) {
                        var5.setWet(false);
                    }
                    if (var5.isInfected()) {
                        var5.setInfected(false);
                    }
                    // 先修头再拉锋利: 锋利上限 = 头部百分比, 头部未修时拉锋利会被钳在低上限
                    // (头部归零时甚至直接钳到 0 → 伤害减半); setHeadCondition 对无头部耐久
                    // 物品内部直接 return, 设 max 不触发归零级联(仅 ≤0 级联)
                    if (headChanged) {
                        var5.setHeadCondition(var5.getHeadConditionMax());
                    }
                    if (var5.hasSharpness() && var5.getSharpness() < var5.getMaxSharpness()) {
                        var5.applyMaxSharpness();
                    }
                }
                boolean visualChanged = false;
                if (isClothingTarget) {
                    Clothing clothingItem = (Clothing)var5;
                    ItemVisual visual = (ItemVisual)var5.getVisual();
                    boolean visualDirty = visual.getTotalBlood() > 0.0f || visual.getHolesNumber() > 0;
                    if (!visualDirty) {
                        for (int var6 = 0; var6 < BloodBodyPartType.MAX.index(); ++var6) {
                            if (visual.getDirt(BloodBodyPartType.FromIndex(var6)) > 0.0f) {
                                visualDirty = true;
                                break;
                            }
                        }
                    }
                    boolean scalarDirty = clothingItem.getDirtiness() > 0.0f || clothingItem.getBloodLevel() > 0.0f;
                    if (visualDirty || scalarDirty) {
                        visualChanged = true;
                        if (visualDirty) {
                            for (int var6 = 0; var6 < BloodBodyPartType.MAX.index(); ++var6) {
                                visual.removeHole(var6);
                                visual.removePatch(var6);
                            }
                            visual.removeBlood();
                            visual.removeDirt();
                        }
                        if (scalarDirty) {
                            clothingItem.setDirtiness(0.0f);
                            clothingItem.setBloodLevel(0.0f);
                        }
                    }
                }
                if (conditionChanged) {
                    var5.setCondition(var5.getConditionMax());
                }
                if (visualChanged) {
                    anyClothingChanged = true;
                }
                if ((conditionChanged || headChanged || visualChanged) && GameClient.client) {
                    var5.syncItemFields();
                }
            }
            if (anyClothingChanged) {
                if (GameClient.client) {
                    INetworkPacket.send(PacketTypes.PacketType.SyncVisuals, var1);
                }
                var1.resetModelNextFrame();
            }
        }
        // 身上衣物填充皮革条(isPadClothing): 修复身上衣物的镜像操作 —— 原版"添加填充物"就是对无洞部位
        // 打补丁(ISRepairClothing.lua: complete 对补洞/加衬垫都调 Clothing.addPatch), 本质是给每个覆盖
        // 部位塞一条 ClothingPatch。数据落 Clothing.patches(HashMap<部位,ClothingPatch>), 防御值在构造器
        // 按 max(1, 类型上限 × tailorLvl/10) 计算(Leather: 刮擦20/咬住10, tailorLvl=10 即满级) —— 免材料
        // 免针线免技能免时间。生效链: getDefForPart 里部位有洞防御归零(所以先 removeHole), hasHole=false
        // (衬垫语义)时补丁防御与衣物自身防御相加, getBodyPartClothingDefense 再对覆盖该部位的所有衣物
        // 求和(消费点 CombatManager.java:3246 / BodyDamage.java:1034)。
        // 多人通道与修复身上衣物同根: SyncVisuals write 直接序列化客户端 patches map, 服务端 parse
        // removeAllPatches 后 addPatchForSync 照单全收, 零校验零日志(SyncVisualsPacket.java:96-136)。
        // tailorLvl 在协议上是裸 byte, 可伪造任意值, 此处固定 10 = 原版满级, 数值不留异常。
        // 详见 analysis/衣物填充皮革条链-分析(已实施完成).md。
        if (this.isPadClothing) {
            boolean anyPaddingChanged = false;
            for (InventoryItem wornItem : var1.getInventory().getItems()) {
                if (wornItem == null || !(wornItem instanceof Clothing) || !(wornItem.getVisual() instanceof ItemVisual)
                        || !var1.isEquippedClothing(wornItem)) {
                    continue;
                }
                Clothing paddedClothing = (Clothing)wornItem;
                ItemVisual paddedVisual = (ItemVisual)wornItem.getVisual();
                boolean itemChanged = false;
                for (BloodBodyPartType part : paddedClothing.getCoveredParts()) {
                    if (part == null) {
                        continue;
                    }
                    Clothing.ClothingPatch patch = paddedClothing.getPatchType(part);
                    boolean needPatch = patch == null || patch.fabricType != Clothing.ClothingPatchFabricType.Leather.index
                            || patch.tailorLvl < 10 || patch.hasHole;
                    boolean needVisual = paddedVisual.getHole(part) > 0.0f || paddedVisual.getLeatherPatch(part) == 0.0f;
                    if (!needPatch && !needVisual) {
                        continue;
                    }
                    itemChanged = true;
                    if (paddedVisual.getHole(part) > 0.0f) {
                        paddedVisual.removeHole(part.index());
                    }
                    paddedVisual.removePatch(part.index());
                    paddedVisual.setLeatherPatch(part);
                    paddedClothing.addPatchForSync(part.index(), 10, Clothing.ClothingPatchFabricType.Leather.index, false);
                }
                if (itemChanged) {
                    anyPaddingChanged = true;
                }
            }
            if (anyPaddingChanged) {
                if (GameClient.client) {
                    INetworkPacket.send(PacketTypes.PacketType.SyncVisuals, var1);
                }
                var1.resetModelNextFrame();
            }
        }
        if (this.isUnlimitedEndurance) {
            var1.getStats().set(CharacterStat.ENDURANCE, 1.0f);
        }
        if (this.isDisableFatigue) {
            var1.getStats().set(CharacterStat.FATIGUE, 0.0f);
        }
        if (this.isDisableHunger) {
            var1.getStats().set(CharacterStat.HUNGER, 0.0f);
        }
        if (this.isDisableThirst) {
            var1.getStats().set(CharacterStat.THIRST, 0.0f);
        }
        if (this.isDisableDrunkenness) {
            var1.getStats().set(CharacterStat.INTOXICATION, 0.0f);
        }
        if (this.isDisableAnger) {
            var1.getStats().set(CharacterStat.ANGER, 0.0f);
        }
        if (this.isDisableFear) {
            var1.getStats().set(CharacterStat.PANIC, 0.0f);
        }
        if (this.isDisablePain) {
            var1.getStats().set(CharacterStat.PAIN, 0.0f);
        }
        if (this.isDisablePanic) {
            var1.getStats().set(CharacterStat.PANIC, 0.0f);
        }
        if (this.isDisableMorale) {
            var1.getStats().set(CharacterStat.MORALE, 1.0f);
        }
        if (this.isDisableStress) {
            var1.getStats().set(CharacterStat.STRESS, 0.0f);
        }
        if (this.isDisableSickness) {
            var1.getStats().set(CharacterStat.SICKNESS, 0.0f);
        }
        if (this.isDisableStressFromCigarettes) {
            var1.getStats().set(CharacterStat.NICOTINE_WITHDRAWAL, 0.0f);
        }
        if (this.isDisableSanity) {
            var1.getStats().set(CharacterStat.SANITY, 1.0f);
        }
        if (this.isDisableBoredomLevel) {
            var1.getStats().set(CharacterStat.BOREDOM, 0.0f);
        }
        if (this.isDisableUnhappynessLevel) {
            var1.getStats().set(CharacterStat.UNHAPPINESS, 0.0f);
        }
        if (this.isDisableWetness) {
            var1.getStats().set(CharacterStat.WETNESS, 0.0f);
        }
        if (this.isDisableInfectionLevel) {
            var1.getStats().set(CharacterStat.ZOMBIE_INFECTION, 0.0f);
        }
        if (this.isDisableFakeInfectionLevel) {
            var1.getStats().set(CharacterStat.FOOD_SICKNESS, 0.0f);
        }
        if (this.isOptimalCalories) {
            var1.getNutrition().setCalories(1200.0f);
        }
        if (this.isOptimalWeight) {
            var1.getNutrition().setWeight(80.0);
        }
    }

    private void bypassDebugMode() {
        if (!this.initialCoreDebugCaptured) {
            this.initialCoreDebugCaptured = true;
            this.initialCoreDebug = Core.debug;
        }
        // 只锁存"开启", 绝不在运行时把 Core.debug 由 true 翻回 false: B42 不支持运行时关闭
        // 调试模式, 关闭会连带把开启时初始化的调试子系统不一致拆除 -> 崩溃/游戏重启 (即用户反馈
        // "同时开启后再关掉解锁调试权限就游戏重启"的根因)。取消勾选改为下次进游戏才生效。
        boolean singlePlayer = GameClient.ingame && !GameClient.client && !GameServer.server;
        if (singlePlayer && this.isBypassDebugMode && !Core.debug) {
            Core.debug = true;
        }
    }

    /** updateVisuals 限频错误记录: 同一 (子功能, 异常类) 只写一条。 */
    private static final java.util.Set<String> VISUALS_ERROR_LOGGED = new java.util.HashSet<>();
    private static final Object[] NO_VISUAL_PLAYERS = {};

    @SubscribeLuaEvent(eventName="OnPostUIDraw")
    public void updateVisuals() {
        boolean drawPlayers = this.isVisualsEnable && (this.isVisualDrawPlayerNickname || this.isVisualDrawPlayerInfo || this.isVisualDrawLineToPlayers);
        boolean fullVision = this.isVisualEnable360Vision && !GameServer.server;
        IsoPlayer localPlayer = (drawPlayers || fullVision) ? IsoPlayer.getInstance() : null;
        Object[] players = localPlayer != null && GameClient.client ? this.snapshotVisualPlayers() : NO_VISUAL_PLAYERS;
        if (drawPlayers && players.length != 0) {
            try { this.updatePlayersVisuals(localPlayer, players); } catch (Exception e) { this.logVisualsErrorOnce("players", e); }
        }
        try { this.updateVehiclesVisuals(); } catch (Exception e) { this.logVisualsErrorOnce("vehicles", e); }
        try { this.updateZombiesVisuals(); } catch (Exception e) { this.logVisualsErrorOnce("zombies", e); }
        try { this.updateAnimalsVisuals(); } catch (Exception e) { this.logVisualsErrorOnce("animals", e); }
        if (fullVision && localPlayer != null) {
            try { this.updateUltraPlayerVision(players); } catch (Exception e) { this.logVisualsErrorOnce("ultraVision", e); }
        }
    }

    private void logVisualsErrorOnce(String step, Exception e) {
        if (VISUALS_ERROR_LOGGED.add(step + ":" + e.getClass().getName())) {
            Logger.printLog("[Visuals] " + step + " update threw (identical errors suppressed): " + e);
        }
    }

    private Object[] snapshotVisualPlayers() {
        try {
            GameClient client = GameClientWrapper.getInstance();
            if (client != null) {
                ArrayList<IsoPlayer> players = client.getPlayers();
                // The live list can shrink during synchronization; both display features need the same snapshot.
                if (!players.isEmpty()) return players.toArray();
            }
        } catch (Exception e) {
            this.logVisualsErrorOnce("playerSnapshot", e);
        }
        return NO_VISUAL_PLAYERS;
    }

    private void updateUltraPlayerVision(Object[] players) {
        IsoWorld world = IsoWorld.instance;
        if (world == null) return;
        IsoCell cell = world.getCell();
        if (cell == null) return;
        int playerIndex = IsoPlayer.getPlayerIndex();
        Set<BaseVehicle> vehicles = cell.getVehicles();
        if (!vehicles.isEmpty()) {
            for (BaseVehicle vehicle : vehicles) setFullVisionAlpha(vehicle, playerIndex);
        }
        ArrayList<IsoZombie> zombies = cell.getZombieList();
        for (int i = 0, size = zombies.size(); i < size; i++) {
            setFullVisionAlpha(zombies.get(i), playerIndex);
        }
        for (Object entry : players) {
            IsoPlayer player = (IsoPlayer) entry;
            if (player != null && !player.isLocalPlayer()) setFullVisionAlpha(player, playerIndex);
        }
    }

    static void setFullVisionAlpha(IsoObject object, int playerIndex) {
        if (object.getAlpha(playerIndex) < 1.0f) {
            object.setAlpha(playerIndex, 1.0f);
        }
    }

    // 二百七十五 (J4/J5): ESP 文本值变化才重建 (WeakHashMap 随实体回收 — 帧内恒定的
    // 字符串不再每实体每帧拼接分配) + 拖车/载具合并单趟遍历 (原两趟全量 + 每车部件线性扫)
    private static final java.util.Map<BaseVehicle, Object[]> VEHICLE_STAT_TEXT = new java.util.WeakHashMap<>();
    private static final java.util.Map<BaseVehicle, Object[]> VEHICLE_EXTRA_TEXT = new java.util.WeakHashMap<>();
    private static final java.util.Map<BaseVehicle, Object[]> VEHICLE_NAME_TEXT = new java.util.WeakHashMap<>();
    private static final java.util.Map<BaseVehicle, Boolean> VEHICLE_HAS_TRAILER_PART = new java.util.WeakHashMap<>();
    private static final java.util.Map<IsoZombie, Object[]> ZOMBIE_HP_TEXT = new java.util.WeakHashMap<>();
    private static final java.util.Map<IsoAnimal, Object[]> ANIMAL_LABEL_TEXT = new java.util.WeakHashMap<>();

    private void updateVehiclesVisuals() {
        IsoPlayer var1;
        // J5 (二百七十五): 拖车 ESP 并入同一趟循环 (原 updateTrailersVisuals 对同一
        // getVehicles() 再全量遍历一遍); 各分支按自身开关独立判定, 单开关开启时行为不变
        if (this.isVisualsEnable && (this.isVisualsVehiclesEnable || this.isVisualDrawLineToVehicle || this.isVisualsTrailersEnable) && (var1 = IsoPlayer.getInstance()) != null) {
            Set<BaseVehicle> var2 = IsoWorld.instance.getCell().getVehicles();
            float var3 = PlayerUtils.getScreenPositionX(var1);
            float var4 = PlayerUtils.getScreenPositionY(var1);
            float var5 = this.vehiclesUIColor.a;
            float var6 = this.vehiclesUIColor.r;
            float var7 = this.vehiclesUIColor.g;
            float var8 = this.vehiclesUIColor.b;
            if (var2 != null && !var2.isEmpty()) {
                float scale = Rendering.espTextScale();
                int lineH = Rendering.getEspLineH();
                // 翻译键为常量, 提到循环外查一次 (getTranslate 每次都走语言解析+映射查找, 逐实体重复查表纯浪费)
                String vehiclePowerLabel = this.isVisualsVehiclesEnable ? CoreMain.getInstance().LuaTranslator.getTranslate("UI_VisualsDraws_VehiclePower") : null;
                String vehicleSpeedLabel = this.isVisualsVehiclesEnable ? CoreMain.getInstance().LuaTranslator.getTranslate("UI_VisualsDraws_VehicleSpeed") : null;
                String vehicleFuelLabel = this.isVisualsVehiclesEnable ? CoreMain.getInstance().LuaTranslator.getTranslate("UI_VisualsDraws_VehicleFuel") : null;
                String vehicleBatteryLabel = this.isVisualsVehiclesEnable ? CoreMain.getInstance().LuaTranslator.getTranslate("UI_VisualsDraws_VehicleBattery") : null;
                String vehicleEngineLabel = this.isVisualsVehiclesEnable ? CoreMain.getInstance().LuaTranslator.getTranslate("UI_VisualsDraws_VehicleEngine") : null;
                for (BaseVehicle var10 : var2) {
                    // 残骸 (烧毁/撞毁) 只是空壳: 没有引擎/油箱/电池可读, 也开不走,
                    // 不进载具信息与载具雷达 (拖车分支同样跳过)
                    if (var10 == null || modcore.utils.VehicleUtils.isWreck(var10)) continue;
                    float var11 = VehicleUtils.getScreenPositionX(var10);
                    float var12 = VehicleUtils.getScreenPositionY(var10);
                    if (this.isVisualsVehiclesEnable) {
                        // J4: 功率/极速文本值变化才重建 (引擎可换装、极速为可写字段, 不能盲缓存;
                        // cached[4] 保留标签引用 — 切语言后标签串变了即失效重建)
                        float power = var10.getEnginePower();
                        float maxSpeed = var10.getMaxSpeed();
                        Object[] statCached = VEHICLE_STAT_TEXT.get(var10);
                        if (statCached == null || (Float)statCached[0] != power || (Float)statCached[2] != maxSpeed || statCached[4] != vehiclePowerLabel) {
                            statCached = new Object[]{power, vehiclePowerLabel + power / 10.0f, maxSpeed, vehicleSpeedLabel + maxSpeed, vehiclePowerLabel};
                            VEHICLE_STAT_TEXT.put(var10, statCached);
                        }
                        Rendering.drawEspTextCenter((String)statCached[1], scale, var11, var12, var6, var7, var8, var5);
                        Rendering.drawEspTextCenter((String)statCached[3], scale, var11, var12 + (float)lineH, var6, var7, var8, var5);

                        // 油/电/引擎耐久: 三项合并一行; 缺件或非有限值不算 0, 由格式化类省略/显示未知。
                        // 油箱缺失时原版百分比返回 0, 这里先判部件存在, 避免把"没油箱"显示成 0%。
                        VehiclePart gasTankPart = var10.getPartById("GasTank");
                        Float fuelPct = gasTankPart == null ? null : var10.getRemainingFuelPercentage();
                        VehiclePart batteryPart = var10.getPartById("Battery");
                        InventoryItem batteryItem = batteryPart == null ? null : batteryPart.getInventoryItem();
                        Integer batteryUses = batteryItem == null ? null : batteryItem.getCurrentUses();
                        Integer batteryMax = batteryItem == null ? null : batteryItem.getMaxUses();
                        VehiclePart enginePart = var10.getPartById("Engine");
                        Integer engineCondition = enginePart == null ? null : enginePart.getCondition();
                        Object[] extraCached = VEHICLE_EXTRA_TEXT.get(var10);
                        if (extraCached == null
                                || extraLineChanged(fuelPct, batteryUses, batteryMax, engineCondition,
                                        vehicleFuelLabel, vehicleBatteryLabel, vehicleEngineLabel,
                                        (Float)extraCached[0], (Integer)extraCached[1], (Integer)extraCached[2],
                                        (Integer)extraCached[3], (String)extraCached[5], (String)extraCached[6],
                                        (String)extraCached[7])) {
                            String line = VehicleEspStats.buildLine(fuelPct, batteryUses, batteryMax,
                                    engineCondition, vehicleFuelLabel, vehicleBatteryLabel, vehicleEngineLabel);
                            extraCached = new Object[]{fuelPct, batteryUses, batteryMax, engineCondition,
                                    line, vehicleFuelLabel, vehicleBatteryLabel, vehicleEngineLabel};
                            VEHICLE_EXTRA_TEXT.put(var10, extraCached);
                        }
                        if (extraCached[4] != null) {
                            Rendering.drawEspTextCenter((String)extraCached[4], scale, var11, var12 + (float)(lineH * 2), var6, var7, var8, var5);
                        }
                    }
                    if (this.isVisualsTrailersEnable && this.hasTrailerPart(var10)) {
                        // 二百三十四 拖车 ESP: 标签始终画; 连线+近端距离数字 <150 才画 (二百二十七 实测口径)
                        Rendering.drawEspTextCenter(this.vehicleDisplayName(var10), scale, var11, var12 - 10.0f, var6, var7, var8, var5);
                        float tdist = PlayerUtils.getDistanceBetweenPlayerAndVehicle(var1, var10);
                        if (tdist < 150.0f) {
                            int tvar12 = (int)tdist;
                            float tratio = (float)Math.max(30, Math.min(150, tvar12)) / (float)Math.sqrt(Math.pow(var11 - var3, 2.0) + Math.pow(var12 - var4, 2.0));
                            Rendering.drawThinLine(var11, var12, var3, var4 + 60.0f, var6, var7, var8, 0.8f);
                            Rendering.drawEspTextCenter(String.valueOf(tvar12), scale, var3 + tratio * (var11 - var3), var4 + 60.0f + tratio * (var12 - var4), var6, var7, var8, var5);
                        }
                    }
                    if (!this.isVisualDrawLineToVehicle) continue;
                    int var13 = (int)PlayerUtils.getDistanceBetweenPlayerAndVehicle(var1, var10);
                    int var14 = Math.max(30, Math.min(150, var13));
                    float var15 = (float)Math.sqrt(Math.pow(var11 - var3, 2.0) + Math.pow(var12 - var4, 2.0));
                    float var16 = (float)var14 / var15;
                    float var17 = var3 + var16 * (var11 - var3);
                    float var18 = var4 + 60.0f + var16 * (var12 - var4);
                    Rendering.drawThinLine(var11, var12, var3, var4 + 60.0f, var6, var7, var8, 0.8f);
                    Rendering.drawEspTextCenter(String.valueOf(var13), scale, var17, var18, var6, var7, var8, var5);
                }
            }
        }
    }

    /**
     * ESP 附加行的缓存比对: 油/电/引擎三项都可能缺失, 用 Objects.equals 而不是拆箱比较 ——
     * 直接 (Float)extraCached[0] 在无油箱车辆上会 NPE, 抛在载具遍历中间会让后面所有车都没数据。
     */
    static boolean extraLineChanged(Float fuelPct, Integer batteryUses, Integer batteryMax, Integer engineCondition,
                                    String fuelLabel, String batteryLabel, String engineLabel,
                                    Float oldFuel, Integer oldUses, Integer oldMax, Integer oldCondition,
                                    String oldFuelLabel, String oldBatteryLabel, String oldEngineLabel) {
        return !Objects.equals(oldFuel, fuelPct)
                || !Objects.equals(oldUses, batteryUses)
                || !Objects.equals(oldMax, batteryMax)
                || !Objects.equals(oldCondition, engineCondition)
                || oldFuelLabel != fuelLabel
                || oldBatteryLabel != batteryLabel
                || oldEngineLabel != engineLabel;
    }


    private boolean hasTrailerPart(BaseVehicle vehicle) {
        Boolean cached = VEHICLE_HAS_TRAILER_PART.get(vehicle);
        if (cached == null) {
            cached = vehicle.getPartById("TrailerAnimalFood") != null;
            VEHICLE_HAS_TRAILER_PART.put(vehicle, cached);
        }
        return cached;
    }

    private void updateZombiesVisuals() {
        IsoPlayer var1;
        if (this.isVisualsEnable && (this.isVisualsZombiesEnable || this.isVisualDrawLineToZombies) && (var1 = IsoPlayer.getInstance()) != null) {
            ArrayList<IsoZombie> var2 = IsoWorld.instance.getCell().getZombieList();
            float var3 = PlayerUtils.getScreenPositionX(var1);
            float var4 = PlayerUtils.getScreenPositionY(var1);
            float var5 = this.zombiesUIColor.a;
            float var6 = this.zombiesUIColor.r;
            float var7 = this.zombiesUIColor.g;
            float var8 = this.zombiesUIColor.b;
            if (var2 != null && !var2.isEmpty()) {
                float scale = Rendering.espTextScale();
                for (IsoZombie var9 : var2) {
                    float var10 = ZombieUtils.getScreenPositionX(var9);
                    float var11 = ZombieUtils.getScreenPositionY(var9);
                    if (this.isVisualsZombiesEnable) {
                        // J4 (二百七十五): HP 文本值变化才重建 — 血量稳定期不再每只每帧拼接分配
                        int hp = (int)(var9.getHealth() * 100.0f);
                        Object[] hpCached = ZOMBIE_HP_TEXT.get(var9);
                        if (hpCached == null || (Integer)hpCached[0] != hp) {
                            hpCached = new Object[]{hp, "HP: " + hp};
                            ZOMBIE_HP_TEXT.put(var9, hpCached);
                        }
                        Rendering.drawEspTextCenter((String)hpCached[1], scale, var10, var11 - 10.0f, var6, var7, var8, var5);
                    }
                    if (!this.isVisualDrawLineToZombies || !(PlayerUtils.getDistanceBetweenPlayerAndZombie(var1, var9) < 150.0f)) continue;
                    int var12 = (int)PlayerUtils.getDistanceBetweenPlayerAndZombie(var1, var9);
                    int var13 = Math.max(30, Math.min(150, var12));
                    float var14 = (float)Math.sqrt(Math.pow(var10 - var3, 2.0) + Math.pow(var11 - var4, 2.0));
                    float var15 = (float)var13 / var14;
                    float var16 = var3 + var15 * (var10 - var3);
                    float var17 = var4 + 60.0f + var15 * (var11 - var4);
                    Rendering.drawThinLine(var10, var11, var3, var4 + 60.0f, var6, var7, var8, 0.8f);
                    Rendering.drawEspTextCenter(String.valueOf(var12), scale, var16, var17, var6, var7, var8, var5);
                }
            }
        }
    }

    // ===================== 动物 ESP (二百二十六) =====================
    // 数据面: AnimalInstanceManager 全局表 (MP 下为本机已同步动物, SP 下加载区内全量)。
    // 物种分组懒加载一次 (读游戏全局 AnimalDefinitions.stages, 同游戏自身读法) + 静态兜底。

    /** 静态兜底: 本 build 实测 10 物种 × 阶段 type 串 (仅动态读失败时启用, 面板永远有选项)。 */
    private static final String[][] ANIMAL_SPECIES_FALLBACK = {
        {"chicken", "chick", "cockerel", "hen"},
        {"cow", "cowcalf", "cow", "bull"},
        {"deer", "fawn", "doe", "buck"},
        {"mouse", "mousepups", "mousefemale", "mouse"},
        {"pig", "piglet", "sow", "boar"},
        {"rabbit", "rabkitten", "rabdoe", "rabbuck"},
        {"raccoon", "raccoonkit", "raccoonsow", "raccoonboar"},
        {"rat", "ratbaby", "ratfemale", "rat"},
        {"sheep", "lamb", "ewe", "ram"},
        {"turkey", "turkeypoult", "turkeyhen", "gobblers"},
    };

    /** 物种显示名词条 (全量字面量); 未登记的物种 (客户端 mod) 显示原始 id 兜底。 */
    private static final String[][] ANIMAL_SPECIES_I18N = {
        {"chicken", "UI_AnimalSpecies_chicken"},
        {"cow", "UI_AnimalSpecies_cow"},
        {"deer", "UI_AnimalSpecies_deer"},
        {"mouse", "UI_AnimalSpecies_mouse"},
        {"pig", "UI_AnimalSpecies_pig"},
        {"rabbit", "UI_AnimalSpecies_rabbit"},
        {"raccoon", "UI_AnimalSpecies_raccoon"},
        {"rat", "UI_AnimalSpecies_rat"},
        {"sheep", "UI_AnimalSpecies_sheep"},
        {"turkey", "UI_AnimalSpecies_turkey"},
    };

    private static java.util.LinkedHashMap<String, java.util.ArrayList<String>> animalSpeciesGroups;
    private static java.util.HashMap<String, String> animalTypeToSpecies;

    /** 物种→阶段 type 串 分组 (懒加载一次 + 会话缓存)。 */
    public static java.util.Map<String, java.util.ArrayList<String>> getAnimalSpeciesGroups() {
        if (animalSpeciesGroups == null) {
            java.util.LinkedHashMap<String, java.util.ArrayList<String>> dyn = CoreAPI.loadAnimalSpeciesFromGame();
            if (dyn == null || dyn.isEmpty()) {
                dyn = new java.util.LinkedHashMap<String, java.util.ArrayList<String>>();
                for (String[] e : ANIMAL_SPECIES_FALLBACK) {
                    java.util.ArrayList<String> types = new java.util.ArrayList<String>();
                    for (int i = 1; i < e.length; ++i) {
                        types.add(e[i]);
                    }
                    dyn.put(e[0], types);
                }
            }
            java.util.HashMap<String, String> rev = new java.util.HashMap<String, String>();
            for (java.util.Map.Entry<String, java.util.ArrayList<String>> en : dyn.entrySet()) {
                for (String t : en.getValue()) {
                    rev.put(t, en.getKey());
                }
            }
            animalTypeToSpecies = rev;
            animalSpeciesGroups = dyn;
        }
        return animalSpeciesGroups;
    }

    /** 物种 id 列表 (字母序, 供下拉框)。 */
    public static java.util.ArrayList<String> getAnimalSpeciesIds() {
        java.util.ArrayList<String> ids = new java.util.ArrayList<String>(CoreAPI.getAnimalSpeciesGroups().keySet());
        java.util.Collections.sort(ids);
        return ids;
    }

    /** 物种显示名 (自加词条; 未登记物种回退原始 id)。 */
    public static String getAnimalSpeciesDisplayName(String speciesId) {
        if (speciesId != null) {
            for (String[] e : ANIMAL_SPECIES_I18N) {
                if (e[0].equals(speciesId)) {
                    return CoreMain.getInstance().LuaTranslator.getTranslate(e[1]);
                }
            }
        }
        return speciesId == null ? "" : speciesId;
    }

    /** 读游戏全局 AnimalDefinitions.stages (结构: [物种].stages[typeKey]); 失败返回 null。 */
    private static java.util.LinkedHashMap<String, java.util.ArrayList<String>> loadAnimalSpeciesFromGame() {
        try {
            KahluaTable env = LuaManager.env;
            if (env == null) {
                return null;
            }
            Object defsObj = env.rawget("AnimalDefinitions");
            if (!(defsObj instanceof KahluaTable)) {
                return null;
            }
            Object stagesObj = ((KahluaTable)defsObj).rawget("stages");
            if (!(stagesObj instanceof KahluaTable)) {
                return null;
            }
            java.util.LinkedHashMap<String, java.util.ArrayList<String>> out = new java.util.LinkedHashMap<String, java.util.ArrayList<String>>();
            KahluaTableIterator it = ((KahluaTable)stagesObj).iterator();
            while (it.advance()) {
                Object key = it.getKey();
                Object val = it.getValue();
                if (key == null || !(val instanceof KahluaTable)) {
                    continue;
                }
                Object subObj = ((KahluaTable)val).rawget("stages");
                if (!(subObj instanceof KahluaTable)) {
                    continue;
                }
                java.util.ArrayList<String> types = new java.util.ArrayList<String>();
                KahluaTableIterator it2 = ((KahluaTable)subObj).iterator();
                while (it2.advance()) {
                    if (it2.getKey() != null) {
                        types.add(String.valueOf(it2.getKey()));
                    }
                }
                if (!types.isEmpty()) {
                    out.put(String.valueOf(key), types);
                }
            }
            return out.isEmpty() ? null : out;
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    /** 动物 type 串 → 物种 id (未登记 type 返回 null)。 */
    private static String speciesIdOfType(String type) {
        if (type == null) {
            return null;
        }
        CoreAPI.getAnimalSpeciesGroups();
        return animalTypeToSpecies == null ? null : animalTypeToSpecies.get(type);
    }

    // ===================== 物种多选 (三百零一) =====================
    // 存储沿用 k84 单串, 多选以逗号分隔; 是否「全部」由 k86 独立表达,
    // 这样「全部」与「自定义但一种都没选」在配置里可区分。

    /** 规范化多选串: 去空白 / 去空项 / 去重, 保持首次出现顺序 (不校验物种是否存在, 兼容客户端 mod)。 */
    public static String normalizeAnimalSpeciesFilter(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<String>();
        for (String part : raw.split(",")) {
            String id = part.trim();
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        return String.join(",", ids);
    }

    /** 当前自定义筛选集合 (按原串缓存; 逐帧渲染路径零重复切分)。 */
    private java.util.HashSet<String> animalSpeciesIdSet() {
        String raw = this.animalSpeciesFilter;
        if (this.animalSpeciesSet != null && Objects.equals(raw, this.animalSpeciesSetKey)) {
            return this.animalSpeciesSet;
        }
        java.util.HashSet<String> set = new java.util.HashSet<String>();
        if (raw != null) {
            for (String part : raw.split(",")) {
                String id = part.trim();
                if (!id.isEmpty()) {
                    set.add(id);
                }
            }
        }
        this.animalSpeciesSetKey = raw;
        this.animalSpeciesSet = set;
        return set;
    }

    /** 追踪清单: 去空、去重、保留顺序、最多 50 条; 名字内不允许分隔符。 */
    public static String normalizeWatchlist(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        java.util.LinkedHashSet<String> kept = new java.util.LinkedHashSet<String>();
        for (String part : raw.split(";")) {
            String name = part.trim();
            if (name.isEmpty() || name.length() > 200 || name.indexOf(';') >= 0) {
                continue;
            }
            kept.add(name);
            if (kept.size() >= 50) {
                break;
            }
        }
        return String.join(";", kept);
    }

    /** 该物种当前是否参与显示: 全部模式恒 true; 自定义模式下空选择 = 一种都不显示。 */
    public boolean isAnimalSpeciesVisible(String speciesId) {
        if (this.isAnimalSpeciesAll) {
            return true;
        }
        if (speciesId == null) {
            return false;
        }
        return this.animalSpeciesIdSet().contains(speciesId);
    }

    private void updateAnimalsVisuals() {
        IsoPlayer var1;
        if (this.isVisualsEnable && (this.isVisualsAnimalsEnable || this.isVisualDrawLineToAnimals) && (var1 = IsoPlayer.getInstance()) != null) {
            IsoObjectID<IsoAnimal> var2 = AnimalInstanceManager.getInstance().getAnimals();
            if (var2 != null) {
                float var3 = PlayerUtils.getScreenPositionX(var1);
                float var4 = PlayerUtils.getScreenPositionY(var1);
                float var5 = this.animalsUIColor.a;
                float var6 = this.animalsUIColor.r;
                float var7 = this.animalsUIColor.g;
                float var8 = this.animalsUIColor.b;
                float scale = Rendering.espTextScale();
                for (IsoAnimal var9 : var2) {
                    if (var9 == null) continue;
                    String speciesId = CoreAPI.speciesIdOfType(var9.getAnimalType());
                    if (!this.isAnimalSpeciesVisible(speciesId)) continue;
                    float var10 = PlayerUtils.getScreenPositionX(var9);
                    float var11 = PlayerUtils.getScreenPositionY(var9);
                    float dist = PlayerUtils.getDistanceBetweenPlayers(var1, var9);
                    if (this.isVisualsAnimalsEnable) {
                        // 二百二十八: 标签只留名字/种类 (距离不再进标签, 用户实测要求 — 距离看线上近端数字即可)
                        Rendering.drawEspTextCenter(this.animalLabel(var9, speciesId), scale, var10, var11 - 10.0f, var6, var7, var8, var5);
                    }
                    if (!this.isVisualDrawLineToAnimals || !(dist < 150.0f)) continue;
                    int var12 = (int)dist;
                    int var13 = Math.max(30, Math.min(150, var12));
                    float var14 = (float)Math.sqrt(Math.pow(var10 - var3, 2.0) + Math.pow(var11 - var4, 2.0));
                    float var15 = (float)var13 / var14;
                    float var16 = var3 + var15 * (var10 - var3);
                    float var17 = var4 + 60.0f + var15 * (var11 - var4);
                    Rendering.drawThinLine(var10, var11, var3, var4 + 60.0f, var6, var7, var8, 0.8f);
                    // 二百二十七 实测修正: 距离数字始终随线标注 (原"标记开启时省去"被用户实测否决 —
                    // 标记开启后近端数字消失, 远处动物的标签又落在屏外, 完全看不到距离)
                    Rendering.drawEspTextCenter(String.valueOf(var12), scale, var16, var17, var6, var7, var8, var5);
                }
            }
        }
    }

    /** 动物标签: 有自定义名时「自定义名 > 物种名」, 否则物种名 (未知物种回退 type 串)。
     *  J4 (二百七十五): 按动物缓存 — 自定义名没变就复用上帧串 (translator 查表+拼接不再逐帧)。 */
    private String animalLabel(IsoAnimal animal, String speciesId) {
        String custom = animal.getCustomName();
        Object[] cached = ANIMAL_LABEL_TEXT.get(animal);
        if (cached != null && Objects.equals(custom, cached[0])) {
            return (String)cached[1];
        }
        String species = speciesId != null ? CoreAPI.getAnimalSpeciesDisplayName(speciesId) : animal.getAnimalType();
        if (species == null) {
            species = "";
        }
        String label;
        if (custom == null || custom.trim().isEmpty()) {
            label = species;
        }
        else {
            label = custom + " > " + species;
        }
        ANIMAL_LABEL_TEXT.put(animal, new Object[]{custom, label});
        return label;
    }

    // ===================== 牲畜拖车 ESP (二百三十四; J5 并入 updateVehiclesVisuals 单趟) =====================
    // 数据面: IsoCell.vehicles (客户端本地集合, 游戏渲染同源, 零发包); 识别 = 部件
    // TrailerAnimalFood (牲畜/马匹拖车共用, modder 同类自动覆盖); 颜色复用载具 ESP 色 (用户拍板)。

    /** 拖车标签: 游戏同款车辆显示名 (IGUI_VehicleName+模型名, ISVehicleMenu 同法; 空则脚本名兜底)。
     *  J4 (二百七十五): 按 carName 缓存 (脚本名不变即复用, 拼键+translator 查表不再逐帧)。 */
    private String vehicleDisplayName(BaseVehicle vehicle) {
        VehicleScript script = vehicle.getScript();
        String carName = script != null ? script.getCarModelName() : null;
        if (carName == null && script != null) {
            carName = script.getName();
        }
        if (carName == null) {
            carName = vehicle.getScriptName();
        }
        if (carName == null) {
            return "";
        }
        Object[] cached = VEHICLE_NAME_TEXT.get(vehicle);
        if (cached != null && carName.equals(cached[0])) {
            return (String)cached[1];
        }
        String result = modcore.utils.VehicleUtils.modelLabel(carName);
        VEHICLE_NAME_TEXT.put(vehicle, new Object[]{carName, result});
        return result;
    }

    private void updatePlayersVisuals(IsoPlayer localPlayer, Object[] players) {
        float localX = PlayerUtils.getScreenPositionX(localPlayer);
        float localY = PlayerUtils.getScreenPositionY(localPlayer);
        float a = this.playersUIColor.a;
        float r = this.playersUIColor.r;
        float g = this.playersUIColor.g;
        float b = this.playersUIColor.b;
        float scale = Rendering.espTextScale();
        int lineH = Rendering.getEspLineH();
        String primaryHandLabel = this.isVisualDrawPlayerInfo ? CoreMain.getInstance().LuaTranslator.getTranslate("UI_VisualsDraws_PrimaryHand") : null;
        String secondaryHandLabel = this.isVisualDrawPlayerInfo ? CoreMain.getInstance().LuaTranslator.getTranslate("UI_VisualsDraws_SecondaryHand") : null;
        for (Object entry : players) {
            IsoPlayer player = (IsoPlayer) entry;
            if (player == null || player.isLocalPlayer()) continue;
            float x = PlayerUtils.getScreenPositionX(player);
            float y = PlayerUtils.getScreenPositionY(player);
            if (this.isVisualDrawPlayerNickname) {
                Rendering.drawEspTextCenter(player.getUsername(), scale, x, y - 30.0f, r, g, b, a);
            }
            if (this.isVisualDrawPlayerInfo) {
                String primary = player.getPrimaryHandItem() != null ? player.getPrimaryHandItem().getDisplayName() : "None";
                String secondary = player.getSecondaryHandItem() != null ? player.getSecondaryHandItem().getDisplayName() : "None";
                Rendering.drawEspTextCenter(primaryHandLabel + primary, scale, x, y + 70.0f, r, g, b, a);
                Rendering.drawEspTextCenter(secondaryHandLabel + secondary, scale, x, y + 70.0f + (float)lineH, r, g, b, a);
            }
            if (!this.isVisualDrawLineToPlayers || !(PlayerUtils.getDistanceBetweenPlayers(localPlayer, player) < 150.0f)) continue;
            int distance = (int)PlayerUtils.getDistanceBetweenPlayers(player, localPlayer);
            int offset = Math.max(30, Math.min(150, distance));
            float length = (float)Math.sqrt(Math.pow(x - localX, 2.0) + Math.pow(y - localY, 2.0));
            float ratio = (float)offset / length;
            float labelX = localX + ratio * (x - localX);
            float labelY = localY + 60.0f + ratio * (y - localY);
            Rendering.drawThinLine(x, y, localX, localY + 60.0f, r, g, b, 0.8f);
            Rendering.drawEspTextCenter(String.valueOf(distance), scale, labelX, labelY, r, g, b, a);
        }
    }

    @SubscribeLuaEvent(eventName="OnRenderTick")
    public synchronized void updateAPI() {
        try {
            this.updateLocalPlayerFeatures();
            this.bypassDebugMode();
            if (ServerSyncBlocker.isProtectionActive()) {
                ServerSyncBlocker.filterIncomingSyncPackets();
            }
        }
        catch (Exception e) {
            Logger.printLog("Error in updateAPI: " + e.getMessage());
        }
    }

    @SubscribeLuaEvent(eventName="OnTick")
    public void onTickUpdate() {
        try {
            modcore.drive.AutoDriveAPI.updateVehicleReset();
            VehicleTeleportAPI.discardRemovedVehicleState();
            IsoPlayer player = IsoPlayer.getInstance();
            if (player == null || player.isDead()) {
                return;
            }
            // 一百三十五 去重: 无限耐力原只有这一处 stomp (旧实现), 一百二十一 又加了一处 →
            // 现合并为本处唯一实现, 门控含 isUnlimitedCondition (旧配置兼容)
            if (this.isUnlimitedEndurance || this.isUnlimitedCondition) {
                player.getStats().set(CharacterStat.ENDURANCE, 1.0f);
            }
            if (this.isDisableFatigue) {
                player.getStats().set(CharacterStat.FATIGUE, 0.0f);
            }
            if (this.isDisableHunger) {
                player.getStats().set(CharacterStat.HUNGER, 0.0f);
            }
            if (this.isDisableThirst) {
                player.getStats().set(CharacterStat.THIRST, 0.0f);
            }
            if (this.isDisableDrunkenness) {
                player.getStats().set(CharacterStat.INTOXICATION, 0.0f);
            }
            if (this.isDisableAnger) {
                player.getStats().set(CharacterStat.ANGER, 0.0f);
            }
            if (this.isDisableFear) {
                player.getStats().set(CharacterStat.PANIC, 0.0f);
            }
            if (this.isDisablePain) {
                player.getStats().set(CharacterStat.PAIN, 0.0f);
            }
            if (this.isDisablePanic) {
                player.getStats().set(CharacterStat.PANIC, 0.0f);
            }
            if (this.isDisableMorale) {
                player.getStats().set(CharacterStat.MORALE, 1.0f);
            }
            if (this.isDisableStress) {
                player.getStats().set(CharacterStat.STRESS, 0.0f);
            }
            if (this.isDisableSickness) {
                player.getStats().set(CharacterStat.SICKNESS, 0.0f);
            }
            if (this.isDisableStressFromCigarettes) {
                player.getStats().set(CharacterStat.NICOTINE_WITHDRAWAL, 0.0f);
            }
            if (this.isDisableSanity) {
                player.getStats().set(CharacterStat.SANITY, 1.0f);
            }
            if (this.isDisableBoredomLevel) {
                player.getStats().set(CharacterStat.BOREDOM, 0.0f);
            }
            if (this.isDisableUnhappynessLevel) {
                player.getStats().set(CharacterStat.UNHAPPINESS, 0.0f);
            }
            if (this.isDisableWetness) {
                player.getStats().set(CharacterStat.WETNESS, 0.0f);
            }
            if (this.isDisableInfectionLevel) {
                player.getStats().set(CharacterStat.ZOMBIE_INFECTION, 0.0f);
            }
            if (this.isDisableFakeInfectionLevel) {
                player.getStats().set(CharacterStat.FOOD_SICKNESS, 0.0f);
            }
            if (this.isOptimalCalories) {
                player.getNutrition().setCalories(1200.0f);
            }
            if (this.isOptimalWeight) {
                player.getNutrition().setWeight(80.0);
            }
            if (ServerSyncBlocker.isProtectionActive()) {
                ServerSyncBlocker.reapplyProtectedValues();
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
    }

    private class SafeExposer
    extends Exposer {
        final /* synthetic */ CoreAPI this$0;

        public SafeExposer(CoreAPI CoreAPI, KahluaConverterManager m, Platform p, KahluaTable e) {
            CoreAPI etherAPI2 = CoreAPI;
            Objects.requireNonNull(etherAPI2);
            this.this$0 = etherAPI2;
            super(m, (J2SEPlatform)p, e);
        }

        public void exposeAPI(LuaMethods methods) {
            for (Method method : methods.getClass().getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                String originalName = method.getName();
                String safeName = originalName;
                this.exposeGlobalFunction(method, safeName);
            }
        }

        public void exposeServerSyncBlocker() {
            for (Method method : ServerSyncBlocker.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                // static method -> global function (was exposeMethod, which only
                // attaches to the class metatable and never became a Lua global)
                this.exposeGlobalClassFunction(LuaManager.env, ServerSyncBlocker.class, method, name);
                Logger.printLog("Exposed ServerSyncBlocker method: " + name);
            }
        }

        public void exposeFishingSpawn() {
            for (Method method : FishingSpawnAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                // static method -> global function: use exposeGlobalClassFunction,
                // NOT exposeMethod (the latter only attaches to the class metatable)
                this.exposeGlobalClassFunction(LuaManager.env, FishingSpawnAPI.class, method, name);
                Logger.printLog("Exposed FishingSpawnAPI method: " + name);
            }
        }

        public void exposeCorpseSpawn() {
            for (Method method : CorpseSpawnAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, CorpseSpawnAPI.class, method, name);
                Logger.printLog("Exposed CorpseSpawnAPI method: " + name);
            }
        }

        // 一百九十 万象天引: B 聚集原语 (isLocal 僵尸环形落位, 通道见 analysis/僵尸吸引与尸群聚集(已实施).md)
        public void exposeZombieGather() {
            for (Method method : ZombieGatherAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, ZombieGatherAPI.class, method, name);
                Logger.printLog("Exposed ZombieGatherAPI method: " + name);
            }
        }

        public void exposeRadioXp() {
            for (Method method : RadioXpAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, RadioXpAPI.class, method, name);
                Logger.printLog("Exposed RadioXpAPI method: " + name);
            }
        }

        public void exposeRateLimiter() {
            for (Method method : PacketRateLimiter.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, PacketRateLimiter.class, method, name);
                Logger.printLog("Exposed PacketRateLimiter method: " + name);
            }
        }

        public void exposeWorldRef() {
            for (Method method : WorldRef.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, WorldRef.class, method, name);
                Logger.printLog("Exposed WorldRef method: " + name);
            }
        }

        /** A2 (八十九): TimedActionReceipt 的 @LuaMethod(global=true) 全量暴露 */
        public void exposeTimedActionReceipt() {
            for (Method method : TimedActionReceipt.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, TimedActionReceipt.class, method, name);
                Logger.printLog("Exposed TimedActionReceipt method: " + name);
            }
        }

        /** C3 探针 (九十一): VehicleTeleportAPI 的 @LuaMethod(global=true) 全量暴露 */
        public void exposeVehicleTeleport() {
            for (Method method : VehicleTeleportAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, VehicleTeleportAPI.class, method, name);
                Logger.printLog("Exposed VehicleTeleportAPI method: " + name);
            }
        }

        /**
         * 任意钥匙点火: VehicleIgnitionAPI 的 @LuaMethod(global=true) 全量暴露
         * (反射循环与 exposeVehicleTeleport 同款; 必须在 loadAPI 的 PrivateGlobals 捕获窗内)。
         */
        public void exposeVehicleIgnition() {
            for (Method method : VehicleIgnitionAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, VehicleIgnitionAPI.class, method, name);
                Logger.printLog("Exposed VehicleIgnitionAPI method: " + name);
            }
        }

        /**
         * 载具修理链路: VehicleRepairAPI 的 @LuaMethod(global=true) 全量暴露
         * (反射循环与 exposeVehicleIgnition 同款; 必须在 loadAPI 的 PrivateGlobals 捕获窗内)。
         */
        public void exposeVehicleRepair() {
            for (Method method : VehicleRepairAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, VehicleRepairAPI.class, method, name);
                Logger.printLog("Exposed VehicleRepairAPI method: " + name);
            }
        }

        /**
         * E2 (2026-09-14 八十八): MousePickAPI 的 @LuaMethod(global=true) 全量暴露
         * (反射循环与 exposeTimedActionReceipt 同款; 必须在 loadAPI 的 PrivateGlobals 捕获窗内调用)。
         */
        public void exposeMousePick() {
            for (Method method : MousePickAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, MousePickAPI.class, method, name);
                Logger.printLog("Exposed MousePickAPI method: " + name);
            }
        }

        public void exposeRenderingAPI() {            for (Method method : RenderingAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, RenderingAPI.class, method, name);
                Logger.printLog("Exposed RenderingAPI method: " + name);
            }
        }

        /**
         * 探鱼雷达 (2026-10-18): FishRadarAPI 的 @LuaMethod(global=true) 全量暴露
         * (反射循环与 exposeRenderingAPI 同款; 必须在 loadAPI 的 PrivateGlobals 捕获窗内)。
         */
        public void exposeFishRadar() {
            for (Method method : FishRadarAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, FishRadarAPI.class, method, name);
                Logger.printLog("Exposed FishRadarAPI method: " + name);
            }
        }

        public void exposeItemScanAPI() {
            for (Method method : ItemScanAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) name = method.getName();
                this.exposeGlobalClassFunction(LuaManager.env, ItemScanAPI.class, method, name);
                Logger.printLog("Exposed ItemScanAPI method: " + name);
            }
        }

        public void exposeVehicleTrack() {
            for (Method method : VehicleTrackAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) name = method.getName();
                this.exposeGlobalClassFunction(LuaManager.env, VehicleTrackAPI.class, method, name);
                Logger.printLog("Exposed VehicleTrackAPI method: " + name);
            }
        }

        public void exposeChat() {
            for (Method method : ChatAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, ChatAPI.class, method, name);
                Logger.printLog("Exposed ChatAPI method: " + name);
            }
        }

        public void exposeRecipes() {
            for (Method method : RecipeAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, RecipeAPI.class, method, name);
                Logger.printLog("Exposed RecipeAPI method: " + name);
            }
        }

        public void exposeWornSpawn() {
            for (Method method : WornSpawnAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, WornSpawnAPI.class, method, name);
                Logger.printLog("Exposed WornSpawnAPI method: " + name);
            }
        }

        public void exposeModScan() {
            for (Method method : ModScanAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, ModScanAPI.class, method, name);
                Logger.printLog("Exposed ModScanAPI method: " + name);
            }
        }

        // 自动驾驶域 (modcore/drive, 研判 §八): 静态 @LuaMethod → 全局函数;
        // 引导时顺带读回持久化配置 (cruiseSpeed/policy, modcore/config/drive.properties)。
        public void exposeAutoDrive() {
            modcore.drive.AutoDriveAPI.loadConfig();
            for (Method method : modcore.drive.AutoDriveAPI.class.getMethods()) {
                if (!method.isAnnotationPresent(LuaMethod.class)) continue;
                LuaMethod annotation = method.getAnnotation(LuaMethod.class);
                String name = annotation.name();
                if (name == null || name.isEmpty()) {
                    name = method.getName();
                }
                this.exposeGlobalClassFunction(LuaManager.env, modcore.drive.AutoDriveAPI.class, method, name);
                Logger.printLog("Exposed AutoDriveAPI method: " + name);
            }
        }

        private void exposeGlobalFunction(Method method, String name) {
            this.exposeMethod(method.getDeclaringClass(), method, name, LuaManager.env);
        }
    }

    public class SafeEtherLuaMethods
    extends LuaMethods {
        final /* synthetic */ CoreAPI this$0;

        public SafeEtherLuaMethods(CoreAPI this$0) {
            CoreAPI CoreAPI = this$0;
            Objects.requireNonNull(CoreAPI);
            this.this$0 = CoreAPI;
        }

        public Object callMethod(String name, Object ... args) {
            String originalName = name;
            if (originalName != null) {
                try {
                    Method method = this.getClass().getMethod(originalName, this.getParameterTypes(args));
                    return method.invoke(this, args);
                }
                catch (Exception e) {
                    Logger.printLog("Error calling method " + originalName + ": " + e.getMessage());
                }
            }
            return null;
        }

        private Class<?>[] getParameterTypes(Object[] args) {
            Class[] types = new Class[args.length];
            for (int i = 0; i < args.length; ++i) {
                types[i] = args[i].getClass();
            }
            return types;
        }
    }
}
