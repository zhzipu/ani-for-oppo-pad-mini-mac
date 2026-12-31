// SPDX-License-Identifier: AGPL-3.0-only
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeModel;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.nio.file.Files;
import java.nio.file.Path;

// Bind the upstream Kotlin entry points to the Mac release feed without changing their JVM ABI.
final class PackageUpdates {
    public static void main(String[] args) throws Exception {
        var file = Path.of(args[0]);
        var version = args[1];
        var cf = ClassFile.of();
        boolean config = file.endsWith("AniBuildConfigDesktop.class");
        var name = config ? "getVersionName" : "checkLatestVersion";
        int[] count = {0};
        var model = cf.parse(file);
        var bytes = cf.transformClass(model, ClassTransform.transformingMethods(
            m -> m.methodName().equalsString(name), (builder, element) -> {
                if (!(element instanceof CodeModel)) {
                    builder.with(element);
                    return;
                }
                count[0]++;
                builder.withCode(code -> {
                    if (config) code.ldc(version);
                    else code.aload(2).aload(3).invokestatic(
                        ClassDesc.of("me.him188.ani.app.desktop.MacUpdates"), "check",
                        MethodTypeDesc.ofDescriptor("(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"));
                    code.areturn();
                });
            }));
        if (count[0] != 1) throw new IllegalStateException("Unsupported upstream class: " + file);
        Files.write(file, bytes);
    }
}
