package carkill;

import java.io.InputStream;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.IllegalClassFormatException;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class CarKillInjector {
    private static final String HOOK = "carkill/CarKillHook";

    private CarKillInjector() {
    }

    public static void install(Instrumentation inst) {
        // JVM-wide guard: a second loadAgent (double-click, two waiting scripts) must not
        // register a second transformer. The property survives across agent class loaders,
        // so it also covers a second copy of this class.
        synchronized (System.getProperties()) {
            if (System.getProperty(CarKillProtocol.INSTALLED_PROPERTY) != null) {
                System.out.println("[CarKill] already attached; skipping duplicate install");
                return;
            }
            System.setProperty(CarKillProtocol.INSTALLED_PROPERTY, "1");
        }
        try {
            inst.addTransformer(new CarKillTransformer(), true);
        } catch (Throwable error) {
            System.clearProperty(CarKillProtocol.INSTALLED_PROPERTY);
            throw error;
        }
        if (!inst.isRetransformClassesSupported()) {
            System.out.println("[CarKill] startup transformer installed");
            return;
        }
        retransform(inst, "zombie.characters.IsoGameCharacter");
        retransform(inst, "zombie.vehicles.BaseVehicle");
        retransform(inst, "zombie.input.GameKeyboard");
        retransform(inst, "zombie.CombatManager");
        retransform(inst, "zombie.iso.IsoObject");
    }

    private static void retransform(Instrumentation inst, String name) {
        try {
            // NOTE: never Class.forName() here. During premain the game may be loading
            // these classes on another thread; forcing definition races it and dies with
            // LinkageError "duplicate class definition". Only touch already-loaded classes;
            // the transformer (registered retransformation-capable) catches the rest at
            // first definition automatically.
            for (Class<?> loaded : inst.getAllLoadedClasses()) {
                if (loaded.getName().equals(name)) {
                    if (inst.isModifiableClass(loaded)) {
                        inst.retransformClasses(loaded);
                    }
                    return;
                }
            }
            // Not loaded yet: the transformer catches the class at first definition.
        } catch (Throwable t) {
            System.err.println("[CarKill] retransform failed: " + name);
            t.printStackTrace();
        }
    }

    // Hierarchy loader for COMPUTE_FRAMES. Set from the target class loader on every
    // transform; the offline TransformCheck sets it to a URLClassLoader over the game jar.
    static volatile ClassLoader hierarchyLoader;

    static void setHierarchyLoader(ClassLoader loader) {
        hierarchyLoader = loader;
    }

    static final class CarKillTransformer implements ClassFileTransformer {
        @Override
        public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                ProtectionDomain pd, byte[] bytes) throws IllegalClassFormatException {
            return transformClass(loader, className, bytes);
        }

        @Override
        public byte[] transform(Module module, ClassLoader loader, String className,
                                Class<?> classBeingRedefined, ProtectionDomain pd, byte[] bytes)
                throws IllegalClassFormatException {
            return transformClass(loader, className, bytes);
        }

        private byte[] transformClass(ClassLoader loader, String className, byte[] bytes) {
            if (className == null || bytes == null) {
                return null;
            }
            if (loader != null) {
                hierarchyLoader = loader;
            }
            // Fail-open: a transformer bug must never kill game startup. Any failure
            // here returns null (original bytes) and only logs.
            try {
                switch (className) {
                    case "zombie/characters/IsoGameCharacter":
                        return rewrite(bytes, this::injectCharacter);
                    case "zombie/vehicles/BaseVehicle":
                        return rewrite(bytes, this::injectVehicle);
                    case "zombie/input/GameKeyboard":
                        return rewrite(bytes, this::injectKeyboard);
                    case "zombie/CombatManager":
                        return rewrite(bytes, this::injectCombatManager);
                    case "zombie/iso/IsoObject":
                        return rewrite(bytes, this::injectObjectCollision);
                    default:
                        return null;
                }
            } catch (Throwable t) {
                System.err.println("[CarKill] transform skipped: " + className);
                t.printStackTrace();
                return null;
            }
        }

        private byte[] rewrite(byte[] bytes, java.util.function.Consumer<ClassNode> inject) {
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            inject.accept(node);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_FRAMES) {
                @Override
                protected String getCommonSuperClass(String type1, String type2) {
                    try {
                        return commonSuper(type1, type2);
                    } catch (Throwable t) {
                        return "java/lang/Object";
                    }
                }
            };
            node.accept(writer);
            return writer.toByteArray();
        }

        /**
         * Byte-based common superclass (mirrors ASM's own algorithm, but resolves the
         * hierarchy from raw class bytes via {@link #hierarchyLoader} resources instead
         * of {@code Class.forName}.
         *
         * <p>forName must NEVER be called from inside a transformer: resolving a class
         * that is currently being defined re-enters defineClass and dies with
         * LinkageError "duplicate class definition", killing game startup.
         * Resource reads define nothing and are safe at any point.
         */
        private String commonSuper(String type1, String type2) throws Exception {
            if (type1.equals(type2)) {
                return type1;
            }
            int dims1 = arrayDims(type1);
            int dims2 = arrayDims(type2);
            if (dims1 != dims2) {
                return "java/lang/Object";
            }
            if (dims1 > 0) {
                String merged = commonSuper(type1.substring(dims1), type2.substring(dims2));
                if (merged.length() == 1) {
                    if (!merged.equals(type1.substring(dims1))) {
                        return "java/lang/Object";
                    }
                    StringBuilder rebuilt = new StringBuilder();
                    for (int i = 0; i < dims1; i++) {
                        rebuilt.append('[');
                    }
                    return rebuilt.append(merged).toString();
                }
                if ("java/lang/Object".equals(merged)) {
                    return "java/lang/Object";
                }
                StringBuilder rebuilt = new StringBuilder();
                for (int i = 0; i < dims1; i++) {
                    rebuilt.append('[');
                }
                return rebuilt.append('L').append(merged).append(';').toString();
            }
            if (type1.length() == 1 || type2.length() == 1) {
                return "java/lang/Object";
            }
            if (isInterface(type1) || isInterface(type2)) {
                return "java/lang/Object";
            }
            Set<String> supers = new HashSet<>();
            for (String current = type1; current != null; current = readSuperName(current)) {
                if (!supers.add(current)) {
                    break;
                }
                if ("java/lang/Object".equals(current)) {
                    break;
                }
            }
            for (String current = type2; current != null; current = readSuperName(current)) {
                if (supers.contains(current)) {
                    return current;
                }
                if ("java/lang/Object".equals(current)) {
                    break;
                }
            }
            return "java/lang/Object";
        }

        private int arrayDims(String internalName) {
            int dims = 0;
            while (dims < internalName.length() && internalName.charAt(dims) == '[') {
                dims++;
            }
            return dims;
        }

        private boolean isInterface(String internalName) throws Exception {
            ClassReader reader = readClassBytes(internalName);
            return reader != null && (reader.getAccess() & Opcodes.ACC_INTERFACE) != 0;
        }

        /** Direct superclass from raw bytes; null at Object, on interfaces, or when unreadable. */
        private String readSuperName(String internalName) throws Exception {
            if ("java/lang/Object".equals(internalName)) {
                return null;
            }
            ClassReader reader = readClassBytes(internalName);
            if (reader == null) {
                return null;
            }
            if ((reader.getAccess() & Opcodes.ACC_INTERFACE) != 0) {
                return null;
            }
            return reader.getSuperName();
        }

        private ClassReader readClassBytes(String internalName) throws Exception {
            ClassLoader loader = hierarchyLoader;
            InputStream in = loader != null
                    ? loader.getResourceAsStream(internalName + ".class")
                    : ClassLoader.getSystemResourceAsStream(internalName + ".class");
            if (in == null) {
                return null;
            }
            try {
                return new ClassReader(in);
            } finally {
                in.close();
            }
        }

        private void injectCharacter(ClassNode node) {
            boolean impact = false;
            boolean runOver = false;
            for (MethodNode method : node.methods) {
                if (!"(F)F".equals(method.desc)) {
                    continue;
                }
                if ("calculateDamageFromVehicleImpact".equals(method.name)) {
                    injectZombieDamage(method);
                    impact = true;
                } else if ("calculateDamageFromVehicleRunOver".equals(method.name)) {
                    injectZombieDamage(method);
                    runOver = true;
                }
            }
            require(impact, "IsoGameCharacter.calculateDamageFromVehicleImpact (F)F");
            require(runOver, "IsoGameCharacter.calculateDamageFromVehicleRunOver (F)F");
        }

        private void injectVehicle(ClassNode node) {
            boolean damage = false;
            boolean impulse = false;
            boolean velocity = false;
            boolean plant = false;
            for (MethodNode method : node.methods) {
                if ("calculateDamageWithCharacter".equals(method.name)
                        && "(Lzombie/characters/IsoGameCharacter;)I".equals(method.desc)) {
                    injectSelfDamage(method);
                    damage = true;
                } else if ("applyImpulseFromHitPedestrian".equals(method.name)
                        && "(Lzombie/characters/IsoGameCharacter;)V".equals(method.desc)) {
                    injectImpulse(method);
                    impulse = true;
                } else if ("updateVelocityMultiplier".equals(method.name) && "()V".equals(method.desc)) {
                    injectVelocity(method);
                    velocity = true;
                } else if ("checkCollisionWithPlant".equals(method.name)
                        && PLANT_DESC.equals(method.desc)) {
                    injectPlantGate(method);
                    plant = true;
                }
            }
            require(damage, "BaseVehicle.calculateDamageWithCharacter (IsoGameCharacter)I");
            require(impulse, "BaseVehicle.applyImpulseFromHitPedestrian (IsoGameCharacter)V");
            require(velocity, "BaseVehicle.updateVelocityMultiplier ()V");
            require(plant, "BaseVehicle.checkCollisionWithPlant " + PLANT_DESC);
        }

        private static final String PLANT_DESC =
                "(Lzombie/iso/IsoGridSquare;Lzombie/iso/IsoObject;Lzombie/iso/Vector2;)V";

        /** 植物碰撞: 开启且本机驾驶 → 整段跳过 (树/灌木/草丛的冲量与音效)。 */
        private void injectPlantGate(MethodNode method) {
            InsnList hook = new InsnList();
            LabelNode original = new LabelNode();
            hook.add(new VarInsnNode(25, 0));
            hook.add(new MethodInsnNode(184, HOOK, "onCheckCollisionWithPlant",
                    "(Lzombie/vehicles/BaseVehicle;)Z", false));
            hook.add(new JumpInsnNode(153, original));
            hook.add(new InsnNode(177));
            hook.add(original);
            method.instructions.insert(hook);
        }

        private static final String OBJECT_COLLISION_DESC = "(Lzombie/iso/Vector2;Lzombie/iso/IsoObject;)V";

        /**
         * IsoObject.Collision: CarSlowFactor 物体冲量与低速擦碰急停。
         * 槽位: 0=this(IsoObject), 1=Vector2 collision, 2=vehicle。
         */
        private void injectObjectCollision(ClassNode node) {
            boolean found = false;
            for (MethodNode method : node.methods) {
                if ("Collision".equals(method.name) && OBJECT_COLLISION_DESC.equals(method.desc)) {
                    InsnList hook = new InsnList();
                    LabelNode original = new LabelNode();
                    hook.add(new VarInsnNode(25, 0));
                    hook.add(new VarInsnNode(25, 2));
                    hook.add(new MethodInsnNode(184, HOOK, "onObjectCollision",
                            "(Lzombie/iso/IsoObject;Lzombie/iso/IsoObject;)Z", false));
                    hook.add(new JumpInsnNode(153, original));
                    hook.add(new InsnNode(177));
                    hook.add(original);
                    method.instructions.insert(hook);
                    found = true;
                }
            }
            require(found, "IsoObject.Collision " + OBJECT_COLLISION_DESC);
        }

        private void injectKeyboard(ClassNode node) {
            boolean found = false;
            for (MethodNode method : node.methods) {
                if ("update".equals(method.name) && "()V".equals(method.desc)) {
                    InsnList hook = new InsnList();
                    hook.add(new MethodInsnNode(184, HOOK, "onKeyboardUpdate", "()V", false));
                    method.instructions.insert(hook);
                    found = true;
                }
            }
            require(found, "GameKeyboard.update ()V");
        }

        private static final String HEADSHOT_DESC =
                "(Lzombie/inventory/types/HandWeapon;Lzombie/characters/IsoGameCharacter;"
                        + "Lzombie/characters/IsoGameCharacter;)I";

        /**
         * CombatManager.processHit 的 SHOT 分支命中部位选择点。
         * 原版在该分支算出部位序号并存入局部槽; 在该赋值前插入钩子替换栈顶值。
         * 形状不符即拒注 (fail-open 保持原版), 与主项目 patchHeadshotOnly 同口径。
         */
        private void injectCombatManager(ClassNode node) {
            boolean hit = false;
            boolean process = false;
            for (MethodNode method : node.methods) {
                if ("processHit".equals(method.name) && HEADSHOT_DESC.equals(method.desc)) {
                    VarInsnNode store = headshotTargetStore(method);
                    InsnList hook = new InsnList();
                    // 局部槽 1 = HandWeapon, 局部槽 2 = wielder
                    hook.add(new VarInsnNode(25, 1));
                    hook.add(new VarInsnNode(25, 2));
                    hook.add(new MethodInsnNode(184, HOOK, "selectTargetBodyPart",
                            "(ILzombie/inventory/types/HandWeapon;Lzombie/characters/IsoGameCharacter;)I", false));
                    method.instructions.insertBefore(store, hook);
                    process = true;
                } else if ("calculateHitChanceData".equals(method.name) && HIT_CHANCE_DESC.equals(method.desc)) {
                    injectHitChance(method);
                    hit = true;
                }
            }
            require(process, "CombatManager.processHit " + HEADSHOT_DESC);
            require(hit, "CombatManager.calculateHitChanceData " + HIT_CHANCE_DESC);
        }

        private static final String HIT_CHANCE_DESC =
                "(Lzombie/characters/IsoGameCharacter;Lzombie/inventory/types/HandWeapon;"
                        + "Lzombie/iso/IsoMovingObject;F)Lzombie/CombatManager$HitChanceData;";

        /**
         * calculateHitChanceData 收尾处改命中概率局部槽。
         * 只改 new HitChanceData(chance, aimPenalty) 之前的概率, 保留原版早退与瞄准惩罚。
         * 槽位与返回形状从字节码现取, 形状不符即拒注。
         */
        private void injectHitChance(MethodNode method) {
            if (!method.desc.equals(HIT_CHANCE_DESC)) {
                throw new IllegalStateException("unexpected calculateHitChanceData descriptor: " + method.desc);
            }
            AbstractInsnNode creation = null;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof TypeInsnNode candidate && candidate.getOpcode() == 187
                        && "zombie/CombatManager$HitChanceData".equals(candidate.desc)) {
                    creation = candidate;
                }
            }
            if (creation == null) {
                throw new IllegalStateException("HitChanceData creation not found in calculateHitChanceData");
            }
            AbstractInsnNode store = previousOpcode(creation);
            AbstractInsnNode dup = nextOpcode(creation);
            AbstractInsnNode chanceLoad = nextOpcode(dup);
            AbstractInsnNode penaltyLoad = nextOpcode(chanceLoad);
            AbstractInsnNode init = nextOpcode(penaltyLoad);
            AbstractInsnNode ret = init == null ? null : nextOpcode(init);
            if (!(store instanceof VarInsnNode chanceSlot) || chanceSlot.getOpcode() != 56) {
                throw new IllegalStateException("hit chance local store not found before HitChanceData");
            }
            if (dup == null || dup.getOpcode() != 89
                    || !(chanceLoad instanceof VarInsnNode) || chanceLoad.getOpcode() != 23
                    || !(penaltyLoad instanceof VarInsnNode) || penaltyLoad.getOpcode() != 23
                    || !(init instanceof MethodInsnNode) || init.getOpcode() != 183
                    || !"zombie/CombatManager$HitChanceData".equals(((MethodInsnNode) init).owner)
                    || !"<init>".equals(((MethodInsnNode) init).name)
                    || !"(FF)V".equals(((MethodInsnNode) init).desc)
                    || ret == null || ret.getOpcode() != 176) {
                throw new IllegalStateException("HitChanceData return shape changed in calculateHitChanceData");
            }
            int hitChanceVar = chanceSlot.var;
            if (((VarInsnNode) chanceLoad).var != hitChanceVar) {
                throw new IllegalStateException("unexpected hit chance operand slot");
            }
            InsnList toInject = new InsnList();
            toInject.add(new VarInsnNode(23, hitChanceVar));
            toInject.add(new VarInsnNode(25, 2)); // HandWeapon
            toInject.add(new VarInsnNode(25, 1)); // wielder
            toInject.add(new VarInsnNode(25, 3)); // target (IsoMovingObject)
            toInject.add(new MethodInsnNode(184, HOOK, "selectHitChance",
                    "(FLzombie/inventory/types/HandWeapon;Lzombie/characters/IsoGameCharacter;"
                            + "Lzombie/iso/IsoMovingObject;)F", false));
            toInject.add(new VarInsnNode(56, hitChanceVar));
            method.instructions.insertBefore(creation, toInject);
        }

        /** 下一条真实指令 (跳过 label/line number/frame)。 */
        private static AbstractInsnNode nextOpcode(AbstractInsnNode from) {
            AbstractInsnNode insn = from == null ? null : from.getNext();
            while (insn != null && insn.getOpcode() < 0) {
                insn = insn.getNext();
            }
            return insn;
        }

        /** 上一条真实指令 (跳过 label/line number/frame)。 */
        private static AbstractInsnNode previousOpcode(AbstractInsnNode from) {
            AbstractInsnNode insn = from == null ? null : from.getPrevious();
            while (insn != null && insn.getOpcode() < 0) {
                insn = insn.getPrevious();
            }
            return insn;
        }

        /** 只接受原版 SHOT → 部位序号槽 → 定点命中的形状; 漂移时抛错交由 fail-open 处理。 */
        private VarInsnNode headshotTargetStore(MethodNode method) {
            if (!method.desc.equals(HEADSHOT_DESC)) {
                throw new IllegalStateException("unexpected processHit descriptor: " + method.desc);
            }
            List<AbstractInsnNode> real = new ArrayList<>();
            for (AbstractInsnNode insn : method.instructions) {
                if (insn.getOpcode() >= 0) {
                    real.add(insn);
                }
            }
            int shot = -1, critChance = -1, critStore = -1, bodyStore = -1, targetedHit = -1;
            for (int i = 0; i < real.size(); i++) {
                AbstractInsnNode insn = real.get(i);
                if (insn instanceof FieldInsnNode field && field.getOpcode() == 178
                        && field.owner.equals("zombie/combat/HitReaction") && field.name.equals("SHOT")
                        && field.desc.equals("Lzombie/combat/HitReaction;")) {
                    if (shot != -1) throw new IllegalStateException("multiple SHOT branches");
                    shot = i;
                }
                if (insn instanceof MethodInsnNode call && call.getOpcode() == 182) {
                    if (call.owner.equals("zombie/characters/IsoPlayer") && call.name.equals("calculateCritChance")
                            && call.desc.equals("(Lzombie/characters/IsoGameCharacter;)I")) {
                        if (critChance != -1) throw new IllegalStateException("multiple critical rolls");
                        critChance = i;
                    }
                    if (call.owner.equals("zombie/characters/IsoGameCharacter") && call.name.equals("setCriticalHit")
                            && call.desc.equals("(Z)V")) {
                        if (critStore != -1) throw new IllegalStateException("multiple critical assignments");
                        critStore = i;
                    }
                    if (call.owner.equals("zombie/CombatManager") && call.name.equals("processTargetedHit")
                            && call.desc.equals("(Lzombie/inventory/types/HandWeapon;Lzombie/characters/IsoGameCharacter;"
                                    + "Lzombie/characters/IsoGameCharacter;Lzombie/core/physics/RagdollBodyPart;"
                                    + "Lzombie/combat/ShotDirection;)V")) {
                        if (targetedHit != -1) throw new IllegalStateException("multiple targeted-hit calls");
                        targetedHit = i;
                    }
                }
                if (insn instanceof VarInsnNode store && store.getOpcode() == 54 && i >= 2
                        && real.get(i - 1) instanceof MethodInsnNode ordinal && ordinal.getOpcode() == 182
                        && ordinal.owner.equals("zombie/core/physics/RagdollBodyPart")
                        && ordinal.name.equals("ordinal") && ordinal.desc.equals("()I")
                        && real.get(i - 2) instanceof FieldInsnNode count && count.getOpcode() == 178
                        && count.owner.equals("zombie/core/physics/RagdollBodyPart")
                        && count.name.equals("BODYPART_COUNT")
                        && count.desc.equals("Lzombie/core/physics/RagdollBodyPart;")) {
                    if (bodyStore != -1) throw new IllegalStateException("multiple target body-part stores");
                    bodyStore = i;
                }
            }
            // b42.22: 暴击掷骰已外移, SHOT 分支里只剩部位选择; 存在时才校验其顺序。
            boolean hasCritical = critChance >= 0 || critStore >= 0;
            boolean ordered = hasCritical
                    ? shot < critChance && critChance < critStore && critStore < bodyStore
                    : shot < bodyStore;
            if (shot < 1 || shot + 1 >= real.size()
                    || !(real.get(shot - 1) instanceof VarInsnNode reaction) || reaction.getOpcode() != 25
                    || !(real.get(shot + 1) instanceof JumpInsnNode branch) || branch.getOpcode() != 166
                    || !ordered
                    || !(bodyStore < targetedHit)) {
                throw new IllegalStateException("processHit shot/critical/body-part order changed");
            }
            VarInsnNode store = (VarInsnNode) real.get(bodyStore);
            int shotEnd = method.instructions.indexOf(branch.label);
            if (shotEnd <= method.instructions.indexOf(real.get(targetedHit))
                    || targetedHit + 2 >= real.size()
                    || !(real.get(targetedHit + 1) instanceof VarInsnNode result)
                    || result.getOpcode() != 21 || result.var != store.var
                    || real.get(targetedHit + 2).getOpcode() != 172) {
                throw new IllegalStateException("processHit targeted-hit return no longer belongs to SHOT");
            }
            return store;
        }

        private void injectZombieDamage(MethodNode method) {
            InsnList hook = new InsnList();
            LabelNode replace = new LabelNode();
            hook.add(new VarInsnNode(25, 0));
            hook.add(new VarInsnNode(23, 1));
            hook.add(new MethodInsnNode(184, HOOK, "onZombieVehicleDamage",
                    "(Lzombie/characters/IsoGameCharacter;F)F", false));
            hook.add(new InsnNode(89));
            hook.add(new MethodInsnNode(184, "java/lang/Float", "isNaN", "(F)Z", false));
            hook.add(new JumpInsnNode(153, replace));
            hook.add(new InsnNode(87));
            method.instructions.insert(hook);
            method.instructions.add(replace);
            method.instructions.add(new InsnNode(174));
        }

        private void injectSelfDamage(MethodNode method) {
            InsnList hook = new InsnList();
            LabelNode original = new LabelNode();
            hook.add(new VarInsnNode(25, 0));
            hook.add(new VarInsnNode(25, 1));
            hook.add(new MethodInsnNode(184, HOOK, "onVehicleHitChrDamage",
                    "(Lzombie/vehicles/BaseVehicle;Lzombie/characters/IsoGameCharacter;)I", false));
            hook.add(new InsnNode(89));
            hook.add(new LdcInsnNode(Integer.MIN_VALUE));
            hook.add(new JumpInsnNode(159, original));
            hook.add(new InsnNode(172));
            hook.add(original);
            hook.add(new InsnNode(87));
            method.instructions.insert(hook);
        }

        private void injectImpulse(MethodNode method) {
            InsnList hook = new InsnList();
            LabelNode original = new LabelNode();
            hook.add(new VarInsnNode(25, 0));
            hook.add(new VarInsnNode(25, 1));
            hook.add(new MethodInsnNode(184, HOOK, "onHitPedestrianImpulse",
                    "(Lzombie/vehicles/BaseVehicle;Lzombie/characters/IsoGameCharacter;)Z", false));
            hook.add(new JumpInsnNode(153, original));
            hook.add(new InsnNode(177));
            hook.add(original);
            method.instructions.insert(hook);
        }

        private void injectVelocity(MethodNode method) {
            InsnList hook = new InsnList();
            LabelNode original = new LabelNode();
            hook.add(new VarInsnNode(25, 0));
            hook.add(new MethodInsnNode(184, HOOK, "onVelocityMultiplier",
                    "(Lzombie/vehicles/BaseVehicle;)Z", false));
            hook.add(new JumpInsnNode(153, original));
            hook.add(new InsnNode(177));
            hook.add(original);
            method.instructions.insert(hook);
        }

        private void require(boolean found, String what) {
            if (!found) {
                // Soft-fail: transformClass catches this and falls back to original bytes.
                // A missing method (game update changed signatures) must degrade to
                // vanilla, never crash startup.
                throw new IllegalStateException("injection skipped: " + what);
            }
        }
    }
}
