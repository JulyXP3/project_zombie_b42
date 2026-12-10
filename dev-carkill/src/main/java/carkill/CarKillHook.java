package carkill;

import zombie.characters.IsoGameCharacter;
import zombie.characters.IsoPlayer;
import zombie.characters.IsoZombie;
import zombie.core.physics.Bullet;
import zombie.core.physics.RagdollBodyPart;
import zombie.input.GameKeyboard;
import zombie.inventory.types.HandWeapon;
import zombie.iso.IsoMovingObject;
import zombie.vehicles.BaseVehicle;

/**
 * 运行期钩子。注入体只调用这里, 本类不含 ASM 类型。
 * 开关默认关; 车秒杀只对玩家驾驶的车、且目标是僵尸生效。
 */
public final class CarKillHook {
    private static final float ZOMBIE_HIT_DAMAGE = 99.0f; // 僵尸血 1.8-3.8 必死; 低于 AntiCheatHitDamage 的 >100 阈值, 留 1 点余量
    private static final int KEY_BACKSLASH = 43; // org.lwjglx.input.Keyboard.KEY_BACKSLASH
    private static final int KEY_RBRACKET = 27;  // org.lwjglx.input.Keyboard.KEY_RBRACKET ("]")

    private static volatile boolean enabled = false;
    /** 枪械只爆头：默认关闭，按 ] 切换。 */
    private static volatile boolean headshotOnly = false;

    private CarKillHook() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void toggle() {
        enabled = !enabled;
        System.out.println("[CarKill] " + (enabled ? "ENABLED" : "DISABLED"));
    }

    public static boolean isHeadshotOnly() {
        return headshotOnly;
    }

    /** 枪械只爆头开关；默认关闭。 */
    public static void toggleHeadshotOnly() {
        headshotOnly = !headshotOnly;
        System.out.println("[CarKill] HeadshotOnly " + (headshotOnly ? "ENABLED" : "DISABLED"));
    }

    /** GameKeyboard.update 每帧一次。只在按下沿切换, 文本输入中不抢键。 */
    public static void onKeyboardUpdate() {
        if (GameKeyboard.isKeyPressed(KEY_BACKSLASH)) {
            toggle();
            GameKeyboard.eatKeyPress(KEY_BACKSLASH);
        }
        if (GameKeyboard.isKeyPressed(KEY_RBRACKET)) {
            toggleHeadshotOnly();
            GameKeyboard.eatKeyPress(KEY_RBRACKET);
        }
    }

    /**
     * calculateDamageFromVehicleImpact / RunOver 头部。
     * 秒杀且目标是僵尸 → 100; 其余 → NaN, 注入体放行原版。
     */
    public static float onZombieVehicleDamage(IsoGameCharacter chr, float impactSpeed) {
        // NOTE: 肇事车辆不在此方法参数里 (原版签名只有 impactSpeed), 无法按车门控;
        // 与主分支秒杀同语义: 开关开 + 目标是僵尸即 100。远程车辆的碰撞不在本机算,
        // 实际只影响自己驾驶的车; 步行时没有车辆撞击会进这个方法。
        if (enabled && chr instanceof IsoZombie) {
            return ZOMBIE_HIT_DAMAGE;
        }
        return Float.NaN;
    }

    /**
     * calculateDamageWithCharacter 头部。
     * 秒杀且目标是僵尸 → 0 (自伤报告不发); 其余 → MIN_VALUE, 注入体放行原版。
     */
    public static int onVehicleHitChrDamage(BaseVehicle vehicle, IsoGameCharacter chr) {
        if (enabled && isPlayerDriven(vehicle) && chr instanceof IsoZombie) {
            return 0;
        }
        return Integer.MIN_VALUE;
    }

    /** applyImpulseFromHitPedestrian 头部。true = 跳过冲量。 */
    public static boolean onHitPedestrianImpulse(BaseVehicle vehicle, IsoGameCharacter chr) {
        return enabled && isPlayerDriven(vehicle) && chr instanceof IsoZombie;
    }

    /**
     * updateVelocityMultiplier 头部。
     * 原生倍率是粘性的, 不能只 return; 必须主动上报 (否则旧倍率残留)。
     * 上限取原版无额外限制时的哨兵 100000.0f、倍率 1.0f —— 工具不再自设速度上限,
     * 手动驾驶按车辆自身极速与原版多人 SpeedLimit 规则行驶。
     * true = 已替换; false = 放行原版。
     */
    public static boolean onVelocityMultiplier(BaseVehicle vehicle) {
        if (!enabled || !isPlayerDriven(vehicle) || vehicle.getController() == null || vehicle.getScript() == null) {
            return false;
        }
        Bullet.setVehicleVelocityMultiplier(vehicle.vehicleId, 100000.0f, 1.0f);
        return true;
    }

    private static boolean isPlayerDriven(BaseVehicle vehicle) {
        if (vehicle == null) {
            return false;
        }
        IsoGameCharacter driver = vehicle.getDriver();
        return driver instanceof zombie.characters.IsoPlayer
                && ((zombie.characters.IsoPlayer) driver).isLocalPlayer();
    }

    /**
     * BaseVehicle.checkCollisionWithPlant 头部。
     * 原版车扫周围格子里的树/灌木/草丛 → 每帧反向冲量, 高速撞树"像被黏住"。
     * 车秒杀开启且是本机驾驶的车 → true, 注入体跳过整段冲量与音效。
     */
    public static boolean onCheckCollisionWithPlant(BaseVehicle vehicle) {
        return enabled && isPlayerDriven(vehicle);
    }

    /**
     * IsoObject.Collision 头部。
     * 原版两个分支都会拖慢穿行: CarSlowFactor 物体 (路牌/垃圾桶/信箱/栅栏) 的反向冲量,
     * 以及低速擦碰时 setSpeedKmHour(0) 直接急停。限速解锁管不到这两条。
     * 车秒杀开启 → true, 注入体整段跳过。
     */
    public static boolean onObjectCollision(zombie.iso.IsoObject self, zombie.iso.IsoObject vehicle) {
        return enabled && vehicle instanceof BaseVehicle car && isPlayerDriven(car);
    }

    /**
     * CombatManager.calculateHitChanceData 收尾处的命中概率槽。
     * 只爆头开启 + 本人用枪射僵尸 → 100 (必中); 其余返回 original, 注入体放行原版。
     * 与主项目 HeadshotRuntime.selectHitChance 同口径: 不改弹道/遮挡/射程, 只改这次概率。
     */
    public static float selectHitChance(float original, HandWeapon weapon,
                                        IsoGameCharacter wielder, IsoMovingObject target) {
        try {
            if (!headshotOnly) {
                return original;
            }
            if (weapon == null || !weapon.isRanged()) {
                return original;
            }
            if (!(wielder instanceof IsoPlayer player) || !player.isLocalPlayer()) {
                return original;
            }
            if (player.isDoHandToHandAttack()) {
                return original;
            }
            if (!(target instanceof IsoZombie)) {
                return original;
            }
            return 100.0f;
        } catch (Throwable t) {
            return original; // 身份/动作状态不可读时保留原版概率
        }
    }

    /**
     * CombatManager.processHit 里 SHOT 分支的命中部位选择点。
     * 只爆头开启 + 本人用枪 → 头部序号; 其余返回 original, 注入体放行原版。
     * 近战和枪托 (isDoHandToHandAttack) 不受影响。
     */
    public static int selectTargetBodyPart(int original, HandWeapon weapon, IsoGameCharacter wielder) {
        try {
            if (!headshotOnly) {
                return original;
            }
            if (weapon == null || !weapon.isRanged()) {
                return original;
            }
            if (!(wielder instanceof IsoPlayer player) || !player.isLocalPlayer()) {
                return original;
            }
            if (player.isDoHandToHandAttack()) {
                return original;
            }
            return RagdollBodyPart.BODYPART_HEAD.ordinal();
        } catch (Throwable t) {
            return original; // 身份/动作状态不可读时保留原版命中部位
        }
    }
}
