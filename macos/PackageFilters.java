/*
 * Copyright (C) 2026 OpenAni and contributors.
 * SPDX-License-Identifier: AGPL-3.0-only
 */
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.TypeCheckInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.nio.file.Files;
import java.nio.file.Path;

// 将 6.5.1 的预编译 app-data 与本地源码使用的推荐过滤、贴片默认值保持一致。
final class PackageFilters {
    private static final ClassDesc ITERABLE = ClassDesc.of("java.lang.Iterable");
    private static final ClassDesc FILTER = ClassDesc.of("me.him188.ani.app.data.network.LocalRecommendations");

    private static void update(Path root, String name, String method) throws Exception {
        Path path = root.resolve("me/him188/ani/app/" + name + ".class");
        var cf = ClassFile.of();
        int[] changes = {0};
        var bytes = cf.transformClass(cf.parse(path), ClassTransform.transformingMethodBodies(
                m -> m.methodName().equalsString(method), (code, instruction) -> {
            if (method.equals("getEffectiveHlsAdFilteringMode")) {
                if (instruction instanceof FieldInstruction field && field.opcode() == Opcode.GETSTATIC
                        && field.name().equalsString("SMART")) {
                    code.getstatic(field.owner().asSymbol(), "ALL", field.typeSymbol());
                    changes[0]++;
                    return;
                }
            } else if (instruction instanceof TypeCheckInstruction cast && cast.opcode() == Opcode.CHECKCAST
                    && cast.type().asSymbol().equals(ITERABLE)) {
                code.with(instruction);
                code.invokestatic(FILTER, "subjects", MethodTypeDesc.of(ITERABLE, ITERABLE));
                changes[0]++;
                return;
            }
            code.with(instruction);
        }));
        if (changes[0] != 1) throw new IllegalStateException("Unexpected release layout in " + name);
        Files.write(path, bytes);
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        update(root, "domain/episode/GetSubjectRecommendationUseCaseImpl", "invoke");
        update(root, "data/network/RecommendationRepository$HomeRecommendationPagingSource", "load");
        update(root, "data/models/preference/VideoScaffoldConfig", "getEffectiveHlsAdFilteringMode");
    }
}
