package com.dawnduskterminal.common;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 内容类的注册名来源检查：{@code modules/<模块>/content/<X>} 下的每一个类都必须声明
 * {@code public static final String ID}，注册名一律由它拼出来，见 AGENTS.md 的「代码约定」一节。
 *
 * <p>仓库没有 JUnit（新增依赖要重写 verification-metadata），所以这里是一个带 {@code main} 的检查，
 * 由 {@code build.gradle} 的 {@code contentIdCheck} 用 {@code JavaExec} 跑，失败时以非零码退出。
 */
public final class ContentIdTest {

    /**
     * 例外表：一文件注册多件互不相关的内容时没有统一的 ID，辅助类与只实现流体行为的类同此。
     * 新增例外必须写在这里，理由写在本段注释或该类的 javadoc 里。
     */
    private static final Set<String> EXEMPT = Set.of(
            // 集合类：一文件注册多件互不相关的内容
            "Materials",
            "Weapons",
            "Trophies",
            "Sunflowers",
            "TerrainStones",
            "TerrainStoneVariants",
            "TowerWood",
            "QuarterStrips",
            "OverworldOres",
            "OwnOres",
            "Lichen",
            "CanopyFrost",
            "Countertops",
            "Sands",
            "LeatherBlocks",
            "RosyGround",
            "WroughtIronGlass",
            "Canocan",
            "FairyDianthus",
            "Experiment052",
            "SusCakes",
            // 注册名由画变体的键推出来，没有单一一串
            "Paintings",
            // 辅助类
            "ExperimentItemSupport",
            // 只实现流体行为，注册在 PortalRegistry / ScorchingTwilightRegistry 里
            "ScorchingTwilightFluid",
            "FallingPortalFluid",
            "WaterfallFluid");

    private static final String REQUIRED = "public static final String ID = ";

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args.length > 0 ? args[0] : "src/main/java/com/dawnduskterminal/modules");
        List<String> offenders = new ArrayList<>();
        List<String> seenExemptions = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String fileName = file.getFileName().toString();
                if (!fileName.endsWith(".java")) {
                    continue;
                }
                if (!"content".equals(file.getParent().getFileName().toString())) {
                    continue;
                }
                String name = fileName.substring(0, fileName.length() - ".java".length());
                boolean hasId = Files.readString(file).contains(REQUIRED);
                if (EXEMPT.contains(name)) {
                    seenExemptions.add(name);
                    if (hasId) {
                        offenders.add(file + ": 列在例外表里，却声明了 ID");
                    }
                } else if (!hasId) {
                    offenders.add(file + ": 缺少 " + REQUIRED);
                }
            }
        }
        for (String name : EXEMPT) {
            if (!seenExemptions.contains(name)) {
                offenders.add("例外表里的 " + name + " 在 content/ 下已经不存在");
            }
        }
        if (!offenders.isEmpty()) {
            offenders.forEach(offender -> System.out.println("FAIL " + offender));
            System.out.println("内容类必须有 public static final String ID，注册名一律由它拼出来");
            System.exit(1);
        }
        System.out.println("contentIdCheck 通过");
    }

    private ContentIdTest() {}
}
