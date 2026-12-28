import com.dawnduskterminal.client.animation.AnimationControllerTest;
import com.dawnduskterminal.client.animation.FnBinding;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.keyframe.bone.BoneKeyFrame;
import com.dawnduskterminal.geckolib3.core.molang.MolangParser;
import com.dawnduskterminal.geckolib3.core.molang.util.StringPool;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.molang.parser.ast.Expression;
import com.dawnduskterminal.molang.parser.ast.VariableExpression;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;
import com.dawnduskterminal.molang.runtime.Function;
import com.dawnduskterminal.molang.runtime.HashMapStruct;
import com.dawnduskterminal.molang.runtime.Struct;
import com.google.gson.JsonParser;
import net.minecraft.server.ChainedJsonException;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 使用真实子进程检查退出码；样例与日志只写入构建目录。 */
public final class CheckTest {
    private static final List<String> COMPONENTS = List.of("x", "y", "z", "w");
    private static final String ANIMATION = """
            {"format_version":"1.8.0","animations":{"test":{
              "loop":true,"bones":{"root":{"rotation":[0,"%s",0]}},
              "timeline":{"0.0":"%s"}
            }}}
            """;

    public static void main(String[] args) throws Exception {
        checkScaleKeyframes();
        checkFnBinding();
        checkRibbonCollision();
        AnimationControllerTest.run();
        Path dir = Files.createDirectories(Path.of(args[0]));
        // 参数文件避免 Windows 命令行长度限制，也覆盖包含空格的路径。
        Path launcher = dir.resolve("launcher args.txt");
        String classpath =
                System.getProperty("java.class.path").replace("\\", "\\\\").replace("\"", "\\\"");
        Files.writeString(launcher, "--class-path\n\"" + classpath + "\"\nCheck\n", StandardCharsets.UTF_8);

        Path valid = sample(dir, "valid animation", "math.sin(query.life_time)", "v.test=ysm.head_yaw;");
        Path unknown = sample(dir, "unknown", "ysm.animcheck_missing_binding", "v.test=1;");
        Path malformed = sample(dir, "malformed", "1 +", "v.test=1;");
        Path timeline = sample(dir, "timeline", "1", "fn.animcheck_missing_binding();");
        Path badClip = dir.resolve("bad-clip.json");
        Files.writeString(badClip, "{\"animations\":{\"test\":{\"animation_length\":\"invalid\"}}}");
        Path empty = dir.resolve("empty.json");
        Files.writeString(empty, "{\"animations\":{}}");

        List<String> failures = new ArrayList<>();
        check(dir, launcher, "valid", true, "exprFailures=0", failures, valid);
        check(dir, launcher, "unknown", false, "first bad expr", failures, unknown);
        check(dir, launcher, "malformed", false, "first bad expr", failures, malformed);
        check(dir, launcher, "timeline", false, "first bad expr", failures, timeline);
        check(dir, launcher, "clip", false, "clipFailures=1", failures, badClip);
        check(dir, launcher, "no-files", false, "No animation files", failures);
        check(dir, launcher, "empty-file", false, "No animation clips", failures, empty);
        check(dir, launcher, "mixed", false, valid.getFileName().toString(), failures, unknown, valid);
        if (!failures.isEmpty()) {
            throw new AssertionError(String.join("\n", failures));
        }
    }

    private static void checkScaleKeyframes() throws ChainedJsonException {
        var root = JsonParser.parseString("""
                {"animations":{"scale_test":{"loop":true,"bones":{"root":{"scale":{
                  "0.0":[1,2,3],"0.5":[2,4,6],"1.0":[4,8,12]
                }}}}}}
                """).getAsJsonObject();
        Animation animation = JsonAnimationUtils.deserializeJsonToAnimation(
                JsonAnimationUtils.getAnimation(root, "scale_test"), new MolangParser(Map.of()));
        if (animation.animationLength != 20.0) {
            throw new AssertionError("Expected 20 ticks, got " + animation.animationLength);
        }
        BoneKeyFrame last = animation.boneAnimations.getFirst().scaleKeyFrames.getLast();
        Vector3f midpoint = last.getLerpPoint(null, 0.5);
        if (!midpoint.equals(new Vector3f(3, 6, 9))) {
            throw new AssertionError("Incorrect XYZ scale at tick 15: " + midpoint);
        }
        System.out.println("PASS scale keyframe duration and XYZ interpolation");
    }

    private static void checkRibbonCollision() {
        String push = "ribb_coll_cube";
        Struct c = struct(2, 3, 4), x = struct(2, 5, 4), y = struct(1, 3, 4), z = struct(2, 3, 5);
        expect("rotated positive", fn(push, struct(2, 4.75, 4), c, x, y, z), 2, 5, 4);
        expect("rotated negative", fn(push, struct(2.75, 3, 4), c, x, y, z), 3, 3, 4);
        expect("equal depths", fn(push, c, c, x, y, z), 2, 3, 3);
        expect("on face", fn(push, z, c, x, y, z), 2, 3, 5);
        expect("outside", fn(push, struct(2, 3, 6), c, x, y, z), 2, 3, 6);
        expect("degenerate", fn(push, c, c, x, y, c), 2, 3, 4);
        System.out.println("PASS YYHQ ribbon collision with rotated boxes");
    }

    private static void checkFnBinding() {
        double h = Math.sqrt(0.5);
        Struct x90 = fn("oltoquaternion", 90.0, 0.0, 0.0);
        Struct y90 = fn("oltoquaternion", 0.0, 90.0, 0.0);
        expect("X90", x90, h, 0, 0, h);
        expect("Y90 * X90", fn("oltoquaternion", 90.0, 90.0, 0.0), 0.5, 0.5, -0.5, 0.5);
        expect("X90 * Y90", fn("quaternionmultiply", x90, y90), 0.5, 0.5, 0.5, 0.5);
        Struct x = struct(1, 0, 0);
        expect("non-unit", fn("quaternionandvector", x, struct(0, 0, 1, 1)), -1, 2, 0);

        String between = "vectortovectorquaternion";
        expect("parallel", fn(between, x, x), 0, 0, 0, 1);
        expect("opposite", fn(between, x, struct(-1, 0, 0)), 1, 0, 0, 0);
        Struct zero = struct(0, 0, 0);
        expect("zero source", fn(between, zero, x), h, 0, 0, h);
        expect("zero target", fn(between, x, zero), h, 0, 0, h);
        // 单精度点积已舍入为 -1，模板仍按非零叉积选取 Z 轴。
        expect("near opposite", fn(between, x, struct(-1, 1e-4, 0)), 0, 0, 1, 0);

        Struct rest = struct(-40, 0, 0);
        Struct first = fn("quaterniontool", fn(between, rest, struct(0, -1, 1)));
        Struct second = fn("quaterniontool", fn(between, rest, struct(-1, 0, 1)));
        expect("left tentacle XYZ", first, 45, 45, 90);
        expect("second joint XYZ", second, 0, 45, 0);
        // 渲染器按 Rz·Ry·Rx 累乘局部旋转，第三段沿第二段方向延伸 18 个模型单位。
        Quaterniond rotation = boneRotation(first);
        Vector3d tip = rotation.transform(new Vector3d(-40, 0, 0));
        tip.add(rotation.mul(boneRotation(second)).transform(new Vector3d(-58, 0, 0)));
        Vector3d expected = new Vector3d(29, -29 - 11 * h, 29 + 69 * h);
        if (!(tip.distance(expected) <= 0.001)) {
            throw new AssertionError("Left tentacle tip: expected " + expected + ", got " + tip);
        }
        System.out.println("PASS FnBinding quaternion functions and left tentacle tip");
    }

    private static Struct fn(String name, Object... values) {
        List<Expression> args = new ArrayList<>();
        for (Object value : values) {
            args.add(new VariableExpression(ctx -> value));
        }
        Function function = (Function) FnBinding.INSTANCE.getProperty(name);
        return (Struct) function.evaluate(ExpressionEvaluator.evaluator(), new Function.ArgumentCollection(args));
    }

    private static Struct struct(double... values) {
        HashMapStruct result = new HashMapStruct();
        for (int i = 0; i < values.length; i++) {
            result.putProperty(StringPool.computeIfAbsent(COMPONENTS.get(i)), values[i]);
        }
        return result;
    }

    private static double component(Struct value, String axis) {
        Object field = value.getProperty(StringPool.computeIfAbsent(axis));
        if (!(field instanceof Number number) || !Double.isFinite(number.doubleValue())) {
            throw new AssertionError("Invalid component " + axis + ": " + field);
        }
        return number.doubleValue();
    }

    private static void expect(String label, Struct value, double... expected) {
        for (int i = 0; i < expected.length; i++) {
            String axis = COMPONENTS.get(i);
            double actual = component(value, axis);
            if (Math.abs(actual - expected[i]) > 1e-5) {
                throw new AssertionError(label + "." + axis + ": expected " + expected[i] + ", got " + actual);
            }
        }
    }

    private static Quaterniond boneRotation(Struct angles) {
        return new Quaterniond()
                .rotationZYX(
                        Math.toRadians(component(angles, "z")),
                        Math.toRadians(component(angles, "y")),
                        Math.toRadians(component(angles, "x")));
    }

    private static Path sample(Path dir, String name, String rotation, String timeline) throws Exception {
        Path file = dir.resolve(name + ".json");
        Files.writeString(file, ANIMATION.formatted(rotation, timeline), StandardCharsets.UTF_8);
        return file;
    }

    private static void check(
            Path dir,
            Path launcher,
            String name,
            boolean success,
            String diagnostic,
            List<String> failures,
            Path... files)
            throws Exception {
        String executable = ProcessHandle.current().info().command().orElseThrow();
        List<String> command = new ArrayList<>(List.of(executable, "@" + launcher));
        for (Path file : files) {
            command.add(file.toString());
        }
        Path log = dir.resolve(name + ".log");
        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        if (!process.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new AssertionError(name + ": 校验进程超时，日志：" + log);
        }
        int exit = process.exitValue();
        String output = Files.readString(log, StandardCharsets.UTF_8);
        if ((exit == 0) != success || !output.contains(diagnostic)) {
            failures.add(name + ": exit=" + exit + ", expectedSuccess=" + success + "\n" + output);
        } else {
            System.out.println("PASS " + name + ": exit=" + exit);
        }
    }
}
