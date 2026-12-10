# 变更记录

## 2026-12-08 · 移除弹药功能，加入枪械只爆头，车秒杀与主项目同步

### 一、移除：50% 不扣弹（AmmoSave）

原功能：按 `=` 切换，50% 概率跳过 `InventoryItem.setCurrentAmmoCount` 的扣减，命中时调
`syncItemFields()` 上行同步，避免服务端按 `AntiCheatHitWeapon: not enough ammo` 踢人。

按用户要求整体移除。删除项：

| 位置 | 内容 |
| --- | --- |
| `CarKillHook` | `ammoSaveEnabled`、`isAmmoSaveEnabled()`、`toggleAmmoSave()`、`onAmmoConsume()`、`isLocalPlayerItem()` |
| `CarKillInjector` | `injectAmmoConsume()`、`zombie/inventory/InventoryItem` 的 retransform 与 transform 分支 |
| `TransformCheck` | `setCurrentAmmoCount` 注入点校验、`onAmmoConsume` 语义校验 |

`=` 热键释放，改作只爆头开关（后改为 `]`，见下条）。

### 二、新增：枪械只爆头（HeadshotOnly）

按 `]` 切换（`KEY_RBRACKET = 27`，键码取自 `org.lwjglx.input.Keyboard` 字节码常量），默认关闭。

**两个注入点**，与主项目 `HeadshotRuntime` 完全同口径：

| 注入点 | 钩子 | 效果 |
| --- | --- | --- |
| `CombatManager.calculateHitChanceData` | `selectHitChance` | 本人用枪射僵尸 → 命中率 100 |
| `CombatManager.processHit`（SHOT 分支） | `selectTargetBodyPart` | 命中部位强制头部 |

**这是 2026-12-08 二次补齐的结果。** 初版只做了 `processHit` 的部位替换，等于只保证"打中必爆头"，
不保证"一定打中"——远距离、移动目标、低瞄准技能时仍会打空，那时没有命中部位可改，用户实测手感与
主项目不一致。补齐 `calculateHitChanceData` 后才对齐主项目"必中 + 必爆头"的完整语义。

**生效范围**（与主项目同一套口径）：

| 条件 | 说明 |
| --- | --- |
| 开关开启 | 默认关闭；未开启时直接返回原值 |
| `weapon.isRanged()` | 只对枪械生效，近战不受影响 |
| `wielder` 是本机玩家 | 不改其他玩家的命中结果 |
| `!isDoHandToHandAttack()` | 排除枪托、推搡等近身动作 |
| `target instanceof IsoZombie` | **仅概率保障**限定僵尸；部位替换不限（`processHit` 已在命中后） |

其余情况一律放行原版。钩子内部整体 `try/catch`，身份或动作状态不可读时返回原值。

**形状守卫**：
- `processHit`：要求 `HitReaction.SHOT` 读取与紧随的条件跳转、可选暴击掷骰（b42.22 起已外移，
  存在时才校验顺序）、`RagdollBodyPart.BODYPART_COUNT → ordinal() → ISTORE` 的部位槽、
  以及部位槽之后的 `processTargetedHit` 及其返回值同属一个 SHOT 分支。
- `calculateHitChanceData`：要求末尾 `new HitChanceData(chance, aimPenalty)` 的
  `dup → fload → fload → <init>(FF)V → freturn` 形状，概率局部槽由 `ISTORE/FSTORE` 现取，
  操作数槽必须与存储槽一致。

任一不满足即抛错，由 fail-open 兜底：该类原样运行并打印
`[CarKill] transform skipped: zombie/CombatManager`，游戏照常启动。

### 三、车秒杀与主项目同步

主项目 `BulletNoClipHook` 覆盖 5 个环节，carkill 原先只覆盖前 3 个。本次补齐后 4、5：

| 环节 | 主项目钩子 | carkill 状态 |
| --- | --- | --- |
| 撞僵尸伤害 99 | `onZombieVehicleDamage` | 已有，一致 |
| 撞击减速冲量跳过 | `onHitPedestrianImpulse` | 已有，一致 |
| 速度上限 100000 / 1.0 | `onVelocityMultiplier` | 已有，一致 |
| **植物碰撞跳过** | `onCheckCollisionWithPlant` | **本次补入** |
| **物体碰撞跳过** | `onObjectCollision` | **本次补入** |

- **植物碰撞**：`BaseVehicle.checkCollisionWithPlant`，描述符
  `(Lzombie/iso/IsoGridSquare;Lzombie/iso/IsoObject;Lzombie/iso/Vector2;)V`。
  原版车扫周围格子的树/灌木/草丛，每帧施加反向冲量，高速撞树"像被黏住"。
- **物体碰撞**：`IsoObject.Collision`，描述符 `(Lzombie/iso/Vector2;Lzombie/iso/IsoObject;)V`。
  两个分支都会拖慢穿行 —— `CarSlowFactor` 物体（路牌/垃圾桶/信箱/栅栏）的反向冲量，
  以及低速擦碰时 `setSpeedKmHour(0)` 直接急停。限速解锁管不到这两条。

carkill 侧的这两个钩子都加了 `isPlayerDriven` 门控（只对本机驾驶的车生效），
而主项目由 `isPhysicsNoClip()` 统一门控。行为等价，carkill 保持自己的开关模型。

### 四、验证

用当前游戏 jar（revision `3d39148846`，42.22.2）跑离线校验：

```
[OK] calculateDamageFromVehicleImpact(F)F
[OK] calculateDamageFromVehicleRunOver(F)F
[OK] calculateDamageWithCharacter(Lzombie/characters/IsoGameCharacter;)I
[OK] applyImpulseFromHitPedestrian(Lzombie/characters/IsoGameCharacter;)V
[OK] updateVelocityMultiplier()V
[OK] update()V
[OK] checkCollisionWithPlant(Lzombie/iso/IsoGridSquare;Lzombie/iso/IsoObject;Lzombie/iso/Vector2;)V
[OK] Collision(Lzombie/iso/Vector2;Lzombie/iso/IsoObject;)V
[OK] calculateHitChanceData(...)Lzombie/CombatManager$HitChanceData;
[OK] processHit(...)I
[OK] velocity limit 100000.0f / multiplier 1.0f
[OK] hook defaults and guards
[CarKill] transform check passed
```

10 个注入点全部命中，每个变换后的类通过 ASM 帧校验（`CheckClassAdapter.verify`），
钩子默认值与守卫语义通过。

**实机验收：通过（2026-12-09，用户实测）。** 本轮验证项：`]` 切换时控制台打印
`HeadshotOnly ENABLED/DISABLED`；开启后远距离射击僵尸不再打空且命中即为头部；
`\` 的车秒杀仍一撞必死；撞树、撞路牌不再被拖慢或急停。离线校验与实机结论一致。

### 五、产物

`dist/car_kill.jar` 与脚本同级的 `car_kill.jar` 已更新。构建产物不入 git。

### 六、流程纠错留档

本次改动最初被误提交到 `project_zombie_b42_pre-release`（前瞻版，专用于操作官方预测试版），
共 4 次提交，且照抄了该目录下 carkill 旧分叉的固定速度上限（65.0f），与实际开发版
（100000.0f 无上限）分叉。

- 已用 `git reset --hard ee4dfa7` 回退前瞻版，误改引用由 tag `carkill-wrong-branch-20261208` 保留；
- 项目规范 `AGENTS.md` 红线 6 已补充三仓对应关系：`project_zombie_b42` = 稳定版、
  `project_zombie_b42_addItem` = 测试与开发版（默认开发位置）、
  `project_zombie_b42_pre-release` = 前瞻版（仅在用户明确指示时操作）；
- 本目录（`addItem/dev-carkill`）才是 carkill 的主场。
