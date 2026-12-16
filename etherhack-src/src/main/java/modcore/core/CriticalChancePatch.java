package modcore.core;

import modcore.utils.Patch;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.List;

/** 在 b42.22 最终暴击掷骰前选取概率，不改原版 RNG 和掷骰后的特殊规则。 */
public final class CriticalChancePatch {
    private static final String TARGET = "zombie/CombatManager";
    private static final String OWNER = "modcore/core/CriticalChanceRuntime";
    private static final String METHOD_DESC = "(Lzombie/characters/IsoPlayer;Lzombie/inventory/types/WeaponType;"
            + "Lzombie/characters/IsoGameCharacter;F)Z";
    private static final String HOOK_DESC = "(FLzombie/characters/IsoPlayer;Lzombie/inventory/types/WeaponType;"
            + "Lzombie/characters/IsoGameCharacter;)F";
    private static final String PROCESS_HIT_DESC = "(Lzombie/inventory/types/HandWeapon;Lzombie/characters/IsoGameCharacter;"
            + "Lzombie/characters/IsoGameCharacter;)I";

    private CriticalChancePatch() {
    }

    public static void install() {
        Patch.injectIntoClass(TARGET, "isCriticalHit", false, CriticalChancePatch::locateRoll, method -> {
            RollPoint point = locateRoll(method);
            InsnList hook = new InsnList();
            hook.add(new VarInsnNode(Opcodes.FLOAD, point.chanceSlot()));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 2));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 3));
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, OWNER, "selectChance", HOOK_DESC, false));
            hook.add(new VarInsnNode(Opcodes.FSTORE, point.chanceSlot()));
            method.instructions.insertBefore(point.bound(), hook);
        }, OWNER, "selectChance");
        // 42.23: processHit 的 SHOT 分支重新加入了一次本地玩家的暴击掷骰
        // `setCriticalHit(Rand.Next(100) < calculateCritChance(target))`；它会在命中结算时
        // 覆盖 pressedAttack 的 isCriticalHit 结果，必须同样改它的概率局部。
        // 注意: processHit 已被 HeadshotPatch 打过 @Injected 标记，不能再用 injectIntoClass
        // (会被"已注入"门挡下) → 走 modifyClass 手工插入，并自行做重复检测保证幂等。
        Patch.modifyClass(TARGET, node -> {
            MethodNode method = null;
            for (MethodNode candidate : node.methods) {
                if (candidate.name.equals("processHit") && PROCESS_HIT_DESC.equals(candidate.desc)) method = candidate;
            }
            if (method == null) throw new IllegalStateException("processHit not found for critical chance patch");
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(OWNER) && call.name.equals("selectChanceForRoll")) {
                    return;   // 同一会话重复安装: 已注入
                }
            }
            AbstractInsnNode chanceCall = locateProcessHitRoll(method);
            InsnList hook = new InsnList();
            hook.add(new InsnNode(Opcodes.I2F));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 2));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 3));
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, OWNER, "selectChanceForRoll",
                    "(FLzombie/characters/IsoGameCharacter;Lzombie/characters/IsoGameCharacter;)F", false));
            hook.add(new InsnNode(Opcodes.F2I));
            method.instructions.insert(chanceCall, hook);
        });
    }

    /** 42.23 processHit: BIPUSH 100; Rand.Next; ALOAD 2; CHECKCAST IsoPlayer; ALOAD 3; calculateCritChance; IF_ICMPGE。 */
    private static AbstractInsnNode locateProcessHitRoll(MethodNode method) {
        if (!PROCESS_HIT_DESC.equals(method.desc)) {
            throw new IllegalStateException("unexpected processHit descriptor: " + method.desc);
        }
        List<AbstractInsnNode> code = new ArrayList<>();
        for (AbstractInsnNode insn : method.instructions) {
            if (insn.getOpcode() >= 0) code.add(insn);
        }
        int chance = -1;
        for (int i = 0; i < code.size(); i++) {
            if (isCall(code.get(i), Opcodes.INVOKEVIRTUAL, "zombie/characters/IsoPlayer", "calculateCritChance",
                    "(Lzombie/characters/IsoGameCharacter;)I")) {
                if (chance != -1) throw new IllegalStateException("multiple processHit critical chances");
                chance = i;
            }
        }
        if (chance < 5 || chance + 1 >= code.size()
                || !(code.get(chance - 5) instanceof IntInsnNode bound) || bound.getOpcode() != Opcodes.BIPUSH
                || bound.operand != 100
                || !isCall(code.get(chance - 4), Opcodes.INVOKESTATIC, "zombie/core/random/Rand", "Next", "(I)I")
                || !isVar(code.get(chance - 3), Opcodes.ALOAD, 2)
                || !(code.get(chance - 2) instanceof TypeInsnNode cast) || cast.getOpcode() != Opcodes.CHECKCAST
                || !cast.desc.equals("zombie/characters/IsoPlayer")
                || !isVar(code.get(chance - 1), Opcodes.ALOAD, 3)
                || !(code.get(chance + 1) instanceof JumpInsnNode cmp) || cmp.getOpcode() != Opcodes.IF_ICMPGE) {
            throw new IllegalStateException("processHit critical roll shape changed");
        }
        return code.get(chance);
    }

    private record RollPoint(AbstractInsnNode bound, int chanceSlot) {}

    private static RollPoint locateRoll(MethodNode method) {
        if (!METHOD_DESC.equals(method.desc)) {
            throw new IllegalStateException("unexpected isCriticalHit descriptor: " + method.desc);
        }
        List<AbstractInsnNode> code = new ArrayList<>();
        for (AbstractInsnNode insn : method.instructions) {
            if (insn.getOpcode() >= 0) code.add(insn);
        }
        // 42.23 起 isCriticalHit 开头多了动物远程暴击的提前返回分支
        // (target instanceof IsoAnimal && weaponType.isRanged() && !isDoHandToHandAttack()):
        //   return Rand.Next(100) < isoPlayer.calculateCritChance(target);
        // 该分支的 calculateCritChance 直接参与 if_icmpge，不会紧接 I2F/FSTORE；
        // 主路径的 `criticalHitChance = isoPlayer.calculateCritChance(target)` 仍是 i2f + fstore 形态。
        int base = -1;
        VarInsnNode baseStore = null;
        for (int i = 0; i < code.size(); i++) {
            if (isCall(code.get(i), Opcodes.INVOKEVIRTUAL, "zombie/characters/IsoPlayer", "calculateCritChance",
                    "(Lzombie/characters/IsoGameCharacter;)I")
                    && i + 2 < code.size() && code.get(i + 1).getOpcode() == Opcodes.I2F
                    && code.get(i + 2) instanceof VarInsnNode store && store.getOpcode() == Opcodes.FSTORE) {
                if (base != -1) throw new IllegalStateException("multiple base critical calculations");
                base = i;
                baseStore = (VarInsnNode) code.get(i + 2);
            }
        }
        if (base < 0) throw new IllegalStateException("isCriticalHit base critical calculation not found");
        int roll = -1;
        int returns = 0;
        for (int i = base + 1; i < code.size(); i++) {
            AbstractInsnNode insn = code.get(i);
            if (isCall(insn, Opcodes.INVOKESTATIC, "zombie/core/random/Rand", "Next", "(I)I")) {
                if (roll != -1) throw new IllegalStateException("multiple critical rolls");
                roll = i;
            }
            if (insn.getOpcode() == Opcodes.IRETURN) returns++;
        }
        if (roll < 0 || base + 2 >= roll || roll + 8 >= code.size() || returns != 1
                || !(code.get(roll - 1) instanceof IntInsnNode bound) || bound.getOpcode() != Opcodes.BIPUSH || bound.operand != 100
                || code.get(roll + 1).getOpcode() != Opcodes.I2F
                || !isVar(code.get(roll + 2), Opcodes.FLOAD, baseStore.var)
                || code.get(roll + 3).getOpcode() != Opcodes.FCMPG
                || !(code.get(roll + 4) instanceof JumpInsnNode compare) || compare.getOpcode() != Opcodes.IFGE
                || code.get(roll + 5).getOpcode() != Opcodes.ICONST_1
                || !(code.get(roll + 6) instanceof JumpInsnNode join) || join.getOpcode() != Opcodes.GOTO
                || code.get(roll + 7).getOpcode() != Opcodes.ICONST_0
                || !(code.get(roll + 8) instanceof VarInsnNode resultStore) || resultStore.getOpcode() != Opcodes.ISTORE
                || nextOpcode(compare.label) != code.get(roll + 7) || nextOpcode(join.label) != resultStore) {
            throw new IllegalStateException("isCriticalHit base/roll/comparison shape changed");
        }
        if (!(code.get(roll - 6) instanceof FieldInsnNode client) || client.getOpcode() != Opcodes.GETSTATIC
                || !client.owner.equals("zombie/network/GameClient") || !client.name.equals("client") || !client.desc.equals("Z")
                || !(code.get(roll - 5) instanceof JumpInsnNode singlePlayer) || singlePlayer.getOpcode() != Opcodes.IFEQ
                || nextOpcode(singlePlayer.label) != code.get(roll - 1)
                || !isVar(code.get(roll - 4), Opcodes.ALOAD, 1)
                || !isCall(code.get(roll - 3), Opcodes.INVOKEVIRTUAL, "zombie/characters/IsoPlayer", "isLocalPlayer", "()Z")
                || !(code.get(roll - 2) instanceof JumpInsnNode remote) || remote.getOpcode() != Opcodes.IFEQ
                || method.instructions.indexOf(remote.label) <= method.instructions.indexOf(resultStore)) {
            throw new IllegalStateException("isCriticalHit local-player gate changed");
        }
        int forbiddenTags = 0;
        int closeKills = 0;
        int knifeRules = 0;
        for (int i = roll + 9; i < code.size(); i++) {
            AbstractInsnNode insn = code.get(i);
            if (insn instanceof FieldInsnNode field) {
                if (field.getOpcode() == Opcodes.GETSTATIC && field.owner.equals("zombie/scripting/objects/ItemTag")
                        && field.name.equals("NO_CRITICALS")) forbiddenTags++;
                if (field.getOpcode() == Opcodes.GETFIELD && field.owner.equals("zombie/network/fields/hit/AttackVars")
                        && field.name.equals("closeKill") && field.desc.equals("Z")) closeKills++;
                if (field.getOpcode() == Opcodes.GETSTATIC && field.owner.equals("zombie/inventory/types/WeaponType")
                        && field.name.equals("KNIFE")) knifeRules++;
            }
        }
        if (forbiddenTags != 1 || closeKills != 3 || knifeRules != 2
                || !isVar(code.get(code.size() - 2), Opcodes.ILOAD, resultStore.var)
                || code.get(code.size() - 1).getOpcode() != Opcodes.IRETURN) {
            throw new IllegalStateException("isCriticalHit special-rule/return shape changed");
        }
        return new RollPoint(bound, baseStore.var);
    }

    private static boolean isCall(AbstractInsnNode insn, int opcode, String owner, String name, String desc) {
        return insn instanceof MethodInsnNode call && call.getOpcode() == opcode
                && call.owner.equals(owner) && call.name.equals(name) && call.desc.equals(desc);
    }

    private static boolean isVar(AbstractInsnNode insn, int opcode, int slot) {
        return insn instanceof VarInsnNode var && var.getOpcode() == opcode && var.var == slot;
    }

    private static AbstractInsnNode nextOpcode(AbstractInsnNode insn) {
        AbstractInsnNode next = insn;
        while (next != null && next.getOpcode() < 0) next = next.getNext();
        return next;
    }
}
