package me.youded.unrestricted.transformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.Arrays;

public class UnrestrictedTransformer implements ClassFileTransformer {
    @Override
    public byte[] transform(
            ClassLoader loader,
            String className,
            Class<?> classBeingRedefined,
            ProtectionDomain protectionDomain,
            byte[] classfileBuffer
    ) {
        if (shouldSkip(className)) return null;

        try {
            ClassReader reader = new ClassReader(classfileBuffer);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);

            boolean changed = false;
            changed |= transformBlacklist(node);
            changed |= transformPollingrate(node);
            changed |= transformReach(node);
            changed |= transformStaff(node);
            changed |= transformTexturePack(node);

            if (!changed) return null;

            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch (Throwable t) {
            System.err.println("[unrestricted] transform error on " + className + ": " + t);
            t.printStackTrace();
            return null;
        }
    }

    private static boolean shouldSkip(String className) {
        if (className == null) return true;
        return className.startsWith("java/")
                || className.startsWith("javax/")
                || className.startsWith("jdk/")
                || className.startsWith("sun/")
                || className.startsWith("com/sun/")
                || className.startsWith("org/objectweb/asm/")
                || className.startsWith("org/spongepowered/")
                || className.startsWith("net/weavemc/")
                || className.startsWith("me/youded/unrestricted/")
                || className.startsWith("kotlin/")
                || className.startsWith("kotlinx/");
    }

    private static boolean transformBlacklist(ClassNode classNode) {
        boolean changed = false;
        for (MethodNode method : classNode.methods) {
            if (!(method.access == Opcodes.ACC_PUBLIC && method.desc.equals("(Lcom/google/gson/JsonElement;)V")))
                continue;

            boolean isBlacklistEnableClass = Arrays.stream(method.instructions.toArray())
                    .filter(LdcInsnNode.class::isInstance)
                    .map(LdcInsnNode.class::cast)
                    .map(it -> it.cst)
                    .anyMatch("modSettings"::equals);

            if (isBlacklistEnableClass) {
                method.instructions.clear();
                method.localVariables.clear();
                method.exceptions.clear();
                method.tryCatchBlocks.clear();
                method.instructions.add(new InsnNode(Opcodes.RETURN));
                System.out.println("[unrestricted] blacklist patched: " + classNode.name + "." + method.name);
                changed = true;
            }
        }
        return changed;
    }

    private static boolean transformPollingrate(ClassNode classNode) {
        boolean changed = false;
        for (MethodNode method : classNode.methods) {
            if (!(method.access == Opcodes.ACC_PUBLIC && method.name.equals("start") && method.desc.equals("()V")))
                continue;

            boolean isPollingrateClass = Arrays.stream(method.instructions.toArray())
                    .filter(LdcInsnNode.class::isInstance)
                    .map(LdcInsnNode.class::cast)
                    .map(it -> it.cst)
                    .anyMatch("Unable to start polling detection thread in headless client!"::equals);

            if (isPollingrateClass) {
                method.instructions.clear();
                method.localVariables.clear();
                method.exceptions.clear();
                method.tryCatchBlocks.clear();
                method.instructions.add(new InsnNode(Opcodes.RETURN));
                System.out.println("[unrestricted] polling-rate patched: " + classNode.name + "." + method.name);
                changed = true;
            }
        }
        return changed;
    }

    private static boolean transformReach(ClassNode classNode) {
        if (!isReachDisplayClass(classNode)) return false;

        boolean changed = false;
        int patchedClampSites = 0;

        for (MethodNode method : classNode.methods) {
            if ("<clinit>".equals(method.name) && "()V".equals(method.desc)) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn instanceof LdcInsnNode && "#.##".equals(((LdcInsnNode) insn).cst)) {
                        method.instructions.set(insn, new LdcInsnNode("0.00"));
                        changed = true;
                    }
                }
                continue;
            }

            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!isMathMinDD(insn)) continue;
                if (!precededByInterfaceReturnD(insn, 6)) continue;

                method.instructions.set(insn, new InsnNode(Opcodes.POP2));
                patchedClampSites++;
                changed = true;
            }
        }

        if (changed) {
            System.out.println("[unrestricted] reach patched: " + classNode.name
                    + " (clamp sites=" + patchedClampSites + ")");
        }
        return changed;
    }

    private static boolean isReachDisplayClass(ClassNode classNode) {
        boolean hasReachDisplayId = false;
        boolean hasFormatPattern = false;
        for (MethodNode m : classNode.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (!(insn instanceof LdcInsnNode)) continue;
                Object cst = ((LdcInsnNode) insn).cst;
                if ("REACH_DISPLAY".equals(cst)) hasReachDisplayId = true;
                else if ("#.##".equals(cst)) hasFormatPattern = true;
                if (hasReachDisplayId && hasFormatPattern) return true;
            }
        }
        return false;
    }

    private static boolean isMathMinDD(AbstractInsnNode insn) {
        if (insn.getOpcode() != Opcodes.INVOKESTATIC) return false;
        MethodInsnNode mi = (MethodInsnNode) insn;
        return "java/lang/Math".equals(mi.owner) && "min".equals(mi.name) && "(DD)D".equals(mi.desc);
    }

    private static boolean precededByInterfaceReturnD(AbstractInsnNode pivot, int lookback) {
        AbstractInsnNode cursor = pivot.getPrevious();
        int steps = 0;
        while (cursor != null && steps < lookback) {
            if (cursor.getOpcode() == Opcodes.INVOKEINTERFACE) {
                MethodInsnNode mi = (MethodInsnNode) cursor;
                if (mi.desc != null && mi.desc.endsWith(")D")) return true;
            }
            cursor = cursor.getPrevious();
            steps++;
        }
        return false;
    }

    private static boolean transformStaff(ClassNode classNode) {
        if (!classReferencesXray(classNode)) return false;

        String boolField = findSingleBooleanField(classNode);
        if (boolField == null) return false;

        MethodNode getter = findFieldGetter(classNode, boolField);
        if (getter == null) return false;
        MethodNode setter = findFieldSetter(classNode, boolField);
        if (setter == null) return false;

        getter.instructions.clear();
        getter.localVariables.clear();
        getter.exceptions.clear();
        getter.tryCatchBlocks.clear();
        getter.instructions.add(new InsnNode(Opcodes.ICONST_1));
        getter.instructions.add(new InsnNode(Opcodes.IRETURN));

        setter.instructions.clear();
        setter.localVariables.clear();
        setter.exceptions.clear();
        setter.tryCatchBlocks.clear();
        setter.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        setter.instructions.add(new InsnNode(Opcodes.ICONST_1));
        setter.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, classNode.name, boolField, "Z"));
        setter.instructions.add(new InsnNode(Opcodes.RETURN));

        System.out.println("[unrestricted] staff patched: " + classNode.name
                + " (getter=" + getter.name + ", setter=" + setter.name + ", field=" + boolField + ")");
        return true;
    }

    private static boolean classReferencesXray(ClassNode classNode) {
        for (MethodNode m : classNode.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof LdcInsnNode && "Xray".equals(((LdcInsnNode) insn).cst)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String findSingleBooleanField(ClassNode classNode) {
        String found = null;
        for (FieldNode f : classNode.fields) {
            if (!"Z".equals(f.desc)) continue;
            if ((f.access & Opcodes.ACC_STATIC) != 0) continue;
            if (found != null) return null;
            found = f.name;
        }
        return found;
    }

    private static MethodNode findFieldGetter(ClassNode classNode, String fieldName) {
        for (MethodNode m : classNode.methods) {
            if (!"()Z".equals(m.desc)) continue;
            if ((m.access & Opcodes.ACC_STATIC) != 0) continue;
            if (loadsOnlyField(m, classNode.name, fieldName, "Z")) return m;
        }
        return null;
    }

    private static MethodNode findFieldSetter(ClassNode classNode, String fieldName) {
        for (MethodNode m : classNode.methods) {
            if (!"(Z)V".equals(m.desc)) continue;
            if ((m.access & Opcodes.ACC_STATIC) != 0) continue;
            if (storesOnlyField(m, classNode.name, fieldName, "Z")) return m;
        }
        return null;
    }

    private static boolean loadsOnlyField(MethodNode m, String owner, String name, String desc) {
        boolean sawGetfield = false;
        for (AbstractInsnNode insn : m.instructions) {
            int op = insn.getOpcode();
            if (op < 0) continue;
            if (insn instanceof FieldInsnNode) {
                FieldInsnNode fi = (FieldInsnNode) insn;
                if (op != Opcodes.GETFIELD) return false;
                if (!fi.owner.equals(owner) || !fi.name.equals(name) || !fi.desc.equals(desc)) return false;
                sawGetfield = true;
            }
        }
        return sawGetfield;
    }

    private static boolean storesOnlyField(MethodNode m, String owner, String name, String desc) {
        boolean sawPutfield = false;
        for (AbstractInsnNode insn : m.instructions) {
            int op = insn.getOpcode();
            if (op < 0) continue;
            if (insn instanceof FieldInsnNode) {
                FieldInsnNode fi = (FieldInsnNode) insn;
                if (op != Opcodes.PUTFIELD) return false;
                if (!fi.owner.equals(owner) || !fi.name.equals(name) || !fi.desc.equals(desc)) return false;
                sawPutfield = true;
            }
        }
        return sawPutfield;
    }

    private static boolean transformTexturePack(ClassNode classNode) {
        boolean changed = false;
        for (MethodNode method : classNode.methods) {
            if (!(method.access == (Opcodes.ACC_PUBLIC + Opcodes.ACC_STATIC)
                    && method.desc.equals("(Ljava/lang/String;)Z")))
                continue;

            boolean isTexturePackClass = Arrays.stream(method.instructions.toArray())
                    .filter(LdcInsnNode.class::isInstance)
                    .map(LdcInsnNode.class::cast)
                    .map(it -> it.cst)
                    .anyMatch("assets/lunar/"::equals);

            if (isTexturePackClass) {
                method.instructions.clear();
                method.localVariables.clear();
                method.exceptions.clear();
                method.tryCatchBlocks.clear();
                method.instructions.add(new InsnNode(Opcodes.ICONST_1));
                method.instructions.add(new InsnNode(Opcodes.IRETURN));
                System.out.println("[unrestricted] texture-pack patched: " + classNode.name + "." + method.name);
                changed = true;
            }
        }
        return changed;
    }
}
