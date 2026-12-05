import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class PatchPlotManager implements Opcodes {
    private static final String PACKAGE = "com/eternity/simulation/village/";
    private static final String MANAGER = PACKAGE + "PlotVillageManager";
    private static final String TERRAIN = PACKAGE + "PlotVillageTerrain";
    private static final String DATA = PACKAGE + "PlotVillageData";
    private static final String DATA_ARGUMENT = "(L" + DATA + ";)V";
    private static final String LEVEL_AND_DATA = "(Lnet/minecraft/server/level/ServerLevel;L" + DATA + ";)V";

    public static void main(String[] args) throws Exception {
        ClassNode node = new ClassNode();
        try (JarFile jar = new JarFile(args[0]);
                var input = jar.getInputStream(jar.getJarEntry(MANAGER + ".class"))) {
            new ClassReader(input).accept(node, 0);
        }
        var tick = node.methods.stream().filter(method -> method.name.equals("tick")).findFirst().orElseThrow();
        boolean hooked = false;
        for (var instruction : tick.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals(DATA) && call.name.equals("get")
                    && call.getNext() instanceof VarInsnNode save && save.getOpcode() == ASTORE && save.var == 3) {
                InsnList prepare = new InsnList();
                prepare.add(new VarInsnNode(ALOAD, 3));
                prepare.add(new MethodInsnNode(INVOKESTATIC, TERRAIN, "prepare", DATA_ARGUMENT, false));
                tick.instructions.insert(save, prepare);
                hooked = true;
                break;
            }
        }
        if (!hooked || !node.methods.removeIf(method -> method.name.equals("search") && method.desc.equals(LEVEL_AND_DATA))) {
            throw new IllegalStateException("Unsupported village manager");
        }
        boolean accelerated = false;
        for (var instruction : tick.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode call && call.name.equals("m_129783_")
                    && call.getNext() instanceof VarInsnNode save && save.getOpcode() == ASTORE && save.var == 2) {
                InsnList accelerate = new InsnList();
                accelerate.add(new VarInsnNode(ALOAD, 2));
                accelerate.add(new MethodInsnNode(INVOKESTATIC, TERRAIN, "accelerate",
                        "(Lnet/minecraft/server/level/ServerLevel;)V", false));
                tick.instructions.insert(save, accelerate);
                accelerated = true;
                break;
            }
        }
        if (!accelerated || !node.methods.removeIf(method -> method.name.equals("lambda$commands$2"))) {
            throw new IllegalStateException("Unsupported search tick or village status command");
        }
        boolean searchHooked = false;
        for (var instruction : tick.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode field && field.owner.equals(DATA) && field.name.equals("searched")
                    && field.getNext() instanceof IntInsnNode limit && limit.operand == 9216
                    && limit.getNext() instanceof JumpInsnNode jump && jump.getOpcode() == IF_ICMPGE) {
                tick.instructions.set(field, new MethodInsnNode(INVOKESTATIC, TERRAIN, "canSearch",
                        "(L" + DATA + ";)Z", false));
                tick.instructions.remove(limit);
                jump.setOpcode(IFEQ);
                searchHooked = true;
                break;
            }
        }
        if (!searchHooked) throw new IllegalStateException("Unsupported search limit");
        var oldPlacement = node.methods.stream()
                .filter(method -> method.name.equals("placeNextChunk") && method.desc.equals(LEVEL_AND_DATA))
                .findFirst().orElseThrow();
        oldPlacement.name = "legacyPlaceNextChunk";
        var locate = node.methods.stream().filter(method -> method.name.equals("lambda$commands$4"))
                .findFirst().orElseThrow();
        boolean locateHooked = false;
        for (var instruction : locate.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode field && field.owner.equals(DATA) && field.name.equals("origin")
                    && field.getNext() instanceof JumpInsnNode jump && jump.getOpcode() == IFNONNULL) {
                locate.instructions.set(field, new MethodInsnNode(INVOKESTATIC, TERRAIN, "locatable",
                        "(L" + DATA + ";)Z", false));
                jump.setOpcode(IFNE);
                locateHooked = true;
                break;
            }
        }
        if (!locateHooked) {
            throw new IllegalStateException("Unsupported village locate command");
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        MethodVisitor search = writer.visitMethod(ACC_PRIVATE | ACC_STATIC, "search", LEVEL_AND_DATA, null, null);
        search.visitCode();
        call(search, TERRAIN, "search");
        search.visitMaxs(0, 0);
        search.visitEnd();

        MethodVisitor placement = writer.visitMethod(ACC_PRIVATE | ACC_STATIC, "placeNextChunk", LEVEL_AND_DATA, null, null);
        placement.visitCode();
        placement.visitVarInsn(ALOAD, 1);
        placement.visitFieldInsn(GETFIELD, DATA, "searchVersion", "I");
        placement.visitInsn(ICONST_3);
        Label legacy = new Label();
        placement.visitJumpInsn(IF_ICMPLT, legacy);
        call(placement, TERRAIN, "place");
        placement.visitLabel(legacy);
        placement.visitFrame(F_SAME, 0, null, 0, null);
        call(placement, MANAGER, "legacyPlaceNextChunk");
        placement.visitMaxs(0, 0);
        placement.visitEnd();

        String context = "com/mojang/brigadier/context/CommandContext";
        String source = "net/minecraft/commands/CommandSourceStack";
        String server = "net/minecraft/server/MinecraftServer";
        var status = writer.visitMethod(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC, "lambda$commands$2",
                "(L" + context + ";)I", null, new String[]{"com/mojang/brigadier/exceptions/CommandSyntaxException"});
        status.visitCode();
        status.visitVarInsn(ALOAD, 0);
        status.visitMethodInsn(INVOKEVIRTUAL, context, "getSource", "()Ljava/lang/Object;", false);
        status.visitTypeInsn(CHECKCAST, source);
        status.visitInsn(DUP);
        status.visitMethodInsn(INVOKEVIRTUAL, source, "m_81377_", "()L" + server + ";", false);
        status.visitMethodInsn(INVOKEVIRTUAL, server, "m_129783_", "()Lnet/minecraft/server/level/ServerLevel;", false);
        status.visitMethodInsn(INVOKESTATIC, DATA, "get", "(Lnet/minecraft/server/level/ServerLevel;)L" + DATA + ";", false);
        status.visitMethodInsn(INVOKESTATIC, TERRAIN, "sendStatus", "(L" + source + ";L" + DATA + ";)I", false);
        status.visitInsn(IRETURN);
        status.visitMaxs(0, 0);
        status.visitEnd();
        writer.visitEnd();

        Path output = Path.of(args[1], MANAGER + ".class");
        Files.createDirectories(output.getParent());
        Files.write(output, writer.toByteArray());
    }

    private static void call(MethodVisitor method, String owner, String name) {
        method.visitVarInsn(ALOAD, 0);
        method.visitVarInsn(ALOAD, 1);
        method.visitMethodInsn(INVOKESTATIC, owner, name, LEVEL_AND_DATA, false);
        method.visitInsn(RETURN);
    }
}
