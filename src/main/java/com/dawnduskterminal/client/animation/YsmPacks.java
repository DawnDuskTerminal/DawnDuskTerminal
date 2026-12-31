package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.NativeGeoMesh;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.molang.MolangParser;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Bone;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Cube;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.FormatVersion;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.RawGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.tree.RawGeometryTree;
import com.dawnduskterminal.geckolib3.geo.render.GeoBuilder;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.resource.GeckoLibCache;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.modules.creature.client.TestGhast592Pose;
import com.dawnduskterminal.modules.ysm.GhastFruityYsm;
import com.dawnduskterminal.modules.ysm.TestGhast592Ysm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ChainedJsonException;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * YSM 模型包：磁盘上的目录布局与解析结果的读取口
 *
 * <p>包按 YSM 的原样布局放在 {@code assets/<namespace>/ysm/<包名>/} 下，一个文件都不改写：
 *
 * <pre>
 * ysm.json                    包元数据，{@code properties.height_scale} 等
 * models/main.json            Bedrock 几何
 * animations/main.animation.json   Molang 表达式写法的动画
 * textures/&lt;名字&gt;.png       贴图，默认贴图由 {@code properties.default_texture} 指定
 * controller/*.json           并行动画控制器（分层关系的原始依据）
 * </pre>
 *
 * <p>几何与动画按文件懒加载并缓存在 {@link GeckoLibCache} 里：表达式解析不便宜，
 * 而这些文件在资源重载之前不会变。
 */
public final class YsmPacks {
    /** 模型包在 jar 里的根目录，一个包就是这下面的一个文件夹 */
    private static final String PACK_ROOT = "ysm/";
    /** YSM 的动画文件命名后缀，列目录时要一并去掉 */
    private static final String ANIMATION_SUFFIX = ".animation";

    private static final Map<ResourceLocation, YsmPack> PACKS = new HashMap<>();
    static final int MISSING_PACK_LIMIT = 128;
    // 缺失记录按访问顺序单独淘汰，避免反复查询同一缺失包，也不挤占已加载的包。
    private static final LinkedHashMap<ResourceLocation, YsmPack> MISSING_PACKS = new LinkedHashMap<>(16, 0.75f, true);
    private static final Map<YsmModel, YsmPack> BUILT_INS = new HashMap<>();
    /** 仅跟踪本代仍有使用方的网格，不延长渲染器或几何的生命周期。 */
    private static final Set<NativeGeoMesh> NATIVE_MESHES = Collections.newSetFromMap(new WeakHashMap<>());

    // 清理资源后递增，供仍存活的渲染器识别并丢弃指向旧网格的缓存。
    private static long generation;

    static long generation() {
        return generation;
    }

    private YsmPacks() {}

    public static YsmPack get(ResourceLocation id) {
        YsmModel model = YsmModel.builtIn(id);
        return model == null ? external(id, YsmPacks::load) : get(model);
    }

    static YsmPack external(ResourceLocation id, Function<ResourceLocation, YsmPack> loader) {
        YsmPack pack = PACKS.get(id);
        if (pack != null) return pack;
        pack = MISSING_PACKS.get(id);
        if (pack != null) return pack;
        pack = loader.apply(id);
        if (pack.model() == null || pack.texture() == null) {
            MISSING_PACKS.put(id, pack);
            if (MISSING_PACKS.size() > MISSING_PACK_LIMIT) MISSING_PACKS.pollFirstEntry();
        } else {
            PACKS.put(id, pack);
        }
        return pack;
    }

    private static YsmPack get(YsmModel model) {
        return BUILT_INS.computeIfAbsent(model, binding -> builtIn(binding, metadata(binding.id())));
    }

    /** 缺包时仍追踪默认变体，但不得将请求包的动作和开关应用于回退模型。 */
    record Selection(
            int sequence,
            boolean requested,
            @Nullable YsmPack override,
            @Nullable YsmModel binding) {
        YsmPack pack() {
            return override != null ? override : get(binding);
        }

        boolean current(YsmPackUser user, boolean allowOverride) {
            return sequence == user.ysmPackSeq()
                    && requested == (allowOverride && !user.ysmPackId().isEmpty())
                    && (override != null || binding == user.defaultYsmModel());
        }
    }

    static Selection select(YsmPackUser user, boolean allowOverride, Function<ResourceLocation, YsmPack> lookup) {
        boolean requested = allowOverride && !user.ysmPackId().isEmpty();
        YsmPack override = requested ? lookup.apply(user.resolvedPack()) : null;
        YsmModel binding = override == null ? user.defaultYsmModel() : YsmModel.builtIn(override.id());
        return new Selection(user.ysmPackSeq(), requested, override, binding);
    }

    /** 仅在创建动画实例时解析覆盖请求。未安装的包在下一次资源重载或重选时重试。 */
    @Nullable
    static YsmPack loadOverride(ResourceLocation id) {
        try {
            YsmPack pack = get(id);
            if (pack.model() != null
                    && pack.texture() != null
                    && Minecraft.getInstance()
                            .getResourceManager()
                            .getResource(pack.texture())
                            .isPresent()
                    && geometry(pack.model()) != null) return pack;
            DawnDuskTerminal.LOGGER.warn("模型包 {} 缺少可用的几何或贴图，已恢复默认模型。", id);
        } catch (RuntimeException error) {
            DawnDuskTerminal.LOGGER.warn("无法加载模型包 {}，已恢复默认模型。", id, error);
        }
        return null;
    }

    public static NativeGeoMesh buildNativeMesh(GeoModel model) {
        RenderSystem.assertOnRenderThread();
        NativeGeoMesh mesh = NativeGeoMesh.build(model);
        NATIVE_MESHES.add(mesh);
        return mesh;
    }

    static void forgetNativeMesh(NativeGeoMesh mesh) {
        RenderSystem.assertOnRenderThread();
        NATIVE_MESHES.remove(mesh);
        mesh.close();
    }

    /** 重载的应用阶段与网格建表、批次提交同在渲染线程，不在后台准备阶段销毁句柄。 */
    public static void invalidate() {
        if (!NATIVE_MESHES.isEmpty()) {
            RenderSystem.assertOnRenderThread();
            NATIVE_MESHES.forEach(NativeGeoMesh::close);
            NATIVE_MESHES.clear();
        }
        PACKS.clear();
        MISSING_PACKS.clear();
        BUILT_INS.clear();
        GeckoLibCache.getInstance().invalidate();
        generation++;
    }

    private static JsonObject metadata(ResourceLocation id) {
        ResourceLocation meta = id.withPath(PACK_ROOT + id.getPath() + "/ysm.json");
        return Minecraft.getInstance().getResourceManager().getResource(meta).isPresent() ? readJson(meta) : null;
    }

    static YsmPack builtIn(YsmModel binding, JsonObject json) {
        var files = binding.animations();
        ResourceLocation main = files.getFirst();
        if (files.size() == 1) {
            animations(main);
        } else {
            AnimationFile merged = new AnimationFile();
            for (ResourceLocation file : files) {
                if (binding == TestGhast592Ysm.MAIN && !file.equals(main)) {
                    TestGhast592Pose.inherit(merged, animations(file));
                } else {
                    merge(merged, animations(file));
                }
            }
            GeckoLibCache.getInstance().getAnimations().put(main, merged);
        }
        String texture = binding.texture().getPath();
        String name = texture.substring(texture.lastIndexOf('/') + 1, texture.length() - ".png".length());
        return index(
                binding.id(),
                Map.of("main", binding.geometry()),
                Map.of("main", main),
                Map.of(name, binding.texture()),
                binding.scale(),
                json);
    }

    private static YsmPack load(ResourceLocation id) {
        // id 是包名（例如 dawnduskterminal:tower_ghast），目录前缀在这里拼，id 里不要再带 ysm/
        String root = PACK_ROOT + id.getPath();
        Map<String, ResourceLocation> models = list(id.getNamespace(), root + "/models", ".json");
        Map<String, ResourceLocation> animations = list(id.getNamespace(), root + "/animations", ".json");
        Map<String, ResourceLocation> textures = list(id.getNamespace(), root + "/textures", ".png");

        YsmPack pack = index(id, models, animations, textures, 1, metadata(id));
        mergeAnimationFiles(pack);
        return pack;
    }

    private static YsmPack index(
            ResourceLocation id,
            Map<String, ResourceLocation> models,
            Map<String, ResourceLocation> animations,
            Map<String, ResourceLocation> textures,
            float scale,
            JsonObject json) {
        String defaultTexture = textures.containsKey("main")
                ? "main"
                : textures.containsKey("ghast")
                        ? "ghast"
                        : textures.keySet().stream().sorted().findFirst().orElse("");
        JsonObject properties = properties(id, json);
        float heightScale = scale(properties, "height_scale", scale, id);
        float widthScale = scale(properties, "width_scale", scale, id);
        if (properties != null && properties.has("default_texture")) {
            JsonElement element = properties.get("default_texture");
            if (element != null
                    && element.isJsonPrimitive()
                    && element.getAsJsonPrimitive().isString()) {
                String declared = element.getAsString();
                if (!textures.containsKey(declared) && YsmModel.builtIn(id) != null) {
                    var available = list(id.getNamespace(), PACK_ROOT + id.getPath() + "/textures", ".png");
                    if (available.containsKey(declared)) textures = available;
                }
                if (textures.containsKey(declared)) {
                    defaultTexture = declared;
                }
            } else {
                DawnDuskTerminal.LOGGER.warn("模型包 {} 的 properties.default_texture 不是字符串，已忽略。", id);
            }
        }
        return new YsmPack(
                id,
                models,
                animations,
                textures,
                defaultTexture,
                heightScale,
                widthScale,
                extraAnimations(id, properties),
                roamingOptions(id, properties));
    }

    @Nullable
    private static JsonObject properties(ResourceLocation id, @Nullable JsonObject json) {
        if (json == null || !json.has("properties")) {
            return null;
        }
        JsonElement element = json.get("properties");
        if (element != null && element.isJsonObject()) {
            return element.getAsJsonObject();
        }
        DawnDuskTerminal.LOGGER.warn("模型包 {} 的 ysm.json 中 properties 不是对象，已按无元数据加载。", id);
        return null;
    }

    private static float scale(@Nullable JsonObject properties, String key, float fallback, ResourceLocation id) {
        if (properties == null || !properties.has(key)) {
            return fallback;
        }
        JsonElement element = properties.get(key);
        if (element != null && element.isJsonPrimitive()) {
            try {
                float value = element.getAsFloat();
                if (Float.isFinite(value) && value > 0) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // 下方统一诊断。
            }
        }
        DawnDuskTerminal.LOGGER.warn("模型包 {} 的 properties.{} 无效，已使用默认值 {}。", id, key, fallback);
        return fallback;
    }

    /**
     * {@code properties.extra_animation}：按钮键 → 片段名
     *
     * <p>YSM 的写法里值是<strong>显示名</strong>（{@code id1} 对应「声音1」），片段名一般就等于键；
     * 但也有键与片段不同的（{@code statue} 播 {@code pose}）。所以逐个按「键优先、其次值」去动画文件里找，
     * 找不到就跳过；值以 {@code #} 开头的是配置表单（{@code extra0}），不是动作。
     *
     * <p>这里只保留键与声明值，真正的片段名在 {@link YsmPack#extraClip} 里按合并后的动画文件解析。
     */
    private static Map<String, String> extraAnimations(ResourceLocation id, @Nullable JsonObject properties) {
        Map<String, String> result = new LinkedHashMap<>();
        if (properties == null || !properties.has("extra_animation")) {
            return result;
        }
        JsonElement declaredElement = properties.get("extra_animation");
        if (declaredElement == null || !declaredElement.isJsonObject()) {
            DawnDuskTerminal.LOGGER.warn("模型包 {} 的 properties.extra_animation 不是对象，已忽略。", id);
            return result;
        }
        JsonObject declared = declaredElement.getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : declared.entrySet()) {
            String key = entry.getKey();
            JsonElement valueElement = entry.getValue();
            String value;
            if (valueElement != null
                    && valueElement.isJsonPrimitive()
                    && valueElement.getAsJsonPrimitive().isString()) {
                value = valueElement.getAsString();
            } else {
                DawnDuskTerminal.LOGGER.warn("模型包 {} 的 properties.extra_animation.{} 不是字符串，已忽略声明值。", id, key);
                value = "";
            }
            if (value.startsWith("#")) {
                continue;
            }
            result.put(key, value);
        }
        return result;
    }

    /**
     * {@code properties.extra_animation_buttons[].config_forms}：模型包声明的外观开关
     *
     * <p>每一条是「一个 Molang 变量 + 类型 + 取值范围」，例如 {@code v.roaming.hat}（帽子）、
     * {@code v.roaming.type}（形态 0..2）、{@code v.cloth}（换衣 0..2）。宿主的职责是把这些变量写进
     * Molang 存储，模型包的 {@code pre_parallel2} 用它们决定哪些部件缩放为 0。
     *
     * <p>不预置默认值：YSM 里未初始化的变量就是 0，和「帽子关、形态 0、贴图 0」的直觉一致。
     */
    private static List<YsmPack.RoamingOption> roamingOptions(ResourceLocation id, @Nullable JsonObject properties) {
        List<YsmPack.RoamingOption> options = new ArrayList<>();
        if (properties == null || !properties.has("extra_animation_buttons")) {
            return options;
        }
        JsonElement buttonsElement = properties.get("extra_animation_buttons");
        if (buttonsElement == null || !buttonsElement.isJsonArray()) {
            DawnDuskTerminal.LOGGER.warn("模型包 {} 的 properties.extra_animation_buttons 不是数组，已忽略外观开关。", id);
            return options;
        }
        for (JsonElement element : buttonsElement.getAsJsonArray()) {
            if (!element.isJsonObject()) {
                DawnDuskTerminal.LOGGER.warn("模型包 {} 的 properties.extra_animation_buttons 含非对象项，已忽略。", id);
                continue;
            }
            JsonObject button = element.getAsJsonObject();
            if (!button.has("config_forms")) {
                continue;
            }
            JsonElement formsElement = button.get("config_forms");
            if (formsElement == null || !formsElement.isJsonArray()) {
                DawnDuskTerminal.LOGGER.warn(
                        "模型包 {} 的 properties.extra_animation_buttons[].config_forms 不是数组，已忽略。", id);
                continue;
            }
            for (JsonElement form : formsElement.getAsJsonArray()) {
                if (!form.isJsonObject()) {
                    DawnDuskTerminal.LOGGER.warn(
                            "模型包 {} 的 properties.extra_animation_buttons[].config_forms 含非对象项，已忽略。", id);
                    continue;
                }
                JsonObject option = form.getAsJsonObject();
                if (!option.has("value")) {
                    continue;
                }
                JsonElement valueElement = option.get("value");
                if (valueElement == null
                        || !valueElement.isJsonPrimitive()
                        || !valueElement.getAsJsonPrimitive().isString()) {
                    DawnDuskTerminal.LOGGER.warn(
                            "模型包 {} 的 properties.extra_animation_buttons[].config_forms[].value 不是字符串，已忽略。", id);
                    continue;
                }
                String variable = valueElement.getAsString();
                if (!variable.startsWith("v.")) {
                    continue;
                }
                String type = stringOption(id, option, "type", "range");
                String title = stringOption(id, option, "title", variable);
                double min = numberOption(id, option, "min", 0.0D);
                double max = numberOption(id, option, "max", 1.0D);
                double step = numberOption(id, option, "step", 1.0D);
                options.add(new YsmPack.RoamingOption(variable.substring(2), type, title, min, max, step));
            }
        }
        return options;
    }

    private static String stringOption(ResourceLocation id, JsonObject option, String key, String fallback) {
        if (!option.has(key)) {
            return fallback;
        }
        JsonElement element = option.get(key);
        if (element != null
                && element.isJsonPrimitive()
                && element.getAsJsonPrimitive().isString()) {
            return element.getAsString();
        }
        DawnDuskTerminal.LOGGER.warn("模型包 {} 的 config_forms[].{} 不是字符串，已使用默认值 {}。", id, key, fallback);
        return fallback;
    }

    private static double numberOption(ResourceLocation id, JsonObject option, String key, double fallback) {
        if (!option.has(key)) {
            return fallback;
        }
        JsonElement element = option.get(key);
        if (element != null && element.isJsonPrimitive()) {
            try {
                double value = element.getAsDouble();
                if (Double.isFinite(value)) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // 下方统一诊断。
            }
        }
        DawnDuskTerminal.LOGGER.warn("模型包 {} 的 config_forms[].{} 无效，已使用默认值 {}。", id, key, fallback);
        return fallback;
    }

    /**
     * 把模型包的动画文件合并成一份，挂在主文件的位置上
     *
     * <p>YSM 的动画分散在多个文件里：{@code main} 是主状态机，{@code extra} 是手动动作
     * （舞蹈、待机语音动作），{@code tlm}/{@code tac} 是兼容层。宿主的控制器只认一个动画文件，
     * 因此这里合并主动作、手部动作与手动动作，供控制器按片段名查找。
     *
     */
    private static void mergeAnimationFiles(YsmPack pack) {
        ResourceLocation main = pack.animation();
        if (main == null) {
            return;
        }
        AnimationFile merged = new AnimationFile();
        merge(merged, animations(main));
        ResourceLocation arm = pack.animations().get("arm");
        if (arm != null) {
            merge(merged, animations(arm));
        }
        ResourceLocation extra = pack.animations().get("extra");
        if (extra != null) {
            merge(merged, animations(extra));
        }
        GeckoLibCache.getInstance().getAnimations().put(main, merged);
    }

    private static void merge(AnimationFile target, AnimationFile source) {
        source.animations().forEach((name, animation) -> {
            if (target.getAnimation(name) == null) {
                target.putAnimation(name, animation);
            }
        });
    }

    /**
     * 文件路径 → 包内键名：去掉目录前缀和扩展名；动画目录里的动画 JSON 再去掉 {@code .animation} 段
     *
     * <p>抽成静态方法是为了能直接测，见 {@code gametest/YsmPackResourceTests}。
     */
    public static String nameFor(String dir, String path, String suffix) {
        String name = path.substring(dir.length() + 1, path.length() - suffix.length());
        if (".json".equals(suffix) && isAnimationDirectory(dir) && name.endsWith(ANIMATION_SUFFIX)) {
            name = name.substring(0, name.length() - ANIMATION_SUFFIX.length());
        }
        return name;
    }

    private static boolean isAnimationDirectory(String dir) {
        return dir.equals("animations") || dir.endsWith("/animations");
    }

    /**
     * 列出一个子目录下的文件，键是文件名去掉扩展名
     *
     * <p>动画文件按 YSM 的约定叫 {@code main.animation.json}，键要写成 {@code main}（不是
     * {@code main.animation}），否则 {@link YsmPack#animation()} 找不到主文件、
     * 退回到排序第一的那一个——{@code extra.animation.json} 正好排在 {@code main} 前面，
     * 结果是主状态机与并行层全部落空（实测症状：所有形态叠加显示、走与站都没有动作）。
     */
    private static Map<String, ResourceLocation> list(String namespace, String dir, String suffix) {
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        Map<String, ResourceLocation> found = new LinkedHashMap<>();
        for (ResourceLocation file : manager.listResources(
                        dir,
                        location -> location.getNamespace().equals(namespace)
                                && location.getPath().endsWith(suffix))
                .keySet()) {
            String path = file.getPath();
            found.put(nameFor(dir, path, suffix), file);
        }
        return found;
    }

    /** 几何，按文件缓存；解析失败返回 null */
    public static GeoModel geometry(ResourceLocation file) {
        GeoModel cached = GeckoLibCache.getInstance().getGeoModels().get(file);
        if (cached != null) {
            return cached;
        }
        try (InputStream stream = open(file)) {
            RawGeoModel raw = Converter.fromInputStream(stream);
            if (raw == null || raw.getFormatVersion() == null || raw.getMinecraftGeometry() == null) {
                DawnDuskTerminal.LOGGER.error("几何文件格式无法识别：{}", file);
                return null;
            }
            if (raw.getFormatVersion() != FormatVersion.NEW) {
                DawnDuskTerminal.LOGGER.error("几何文件版本 {} 不被支持，请联系模型作者：{}", raw.getFormatVersion(), file);
                return null;
            }
            GeoModel model = buildGeometry(file, raw);
            GeckoLibCache.getInstance().getGeoModels().put(file, model);
            return model;
        } catch (IOException | RuntimeException error) {
            DawnDuskTerminal.LOGGER.error("几何文件读取失败：{}", file, error);
            return null;
        }
    }

    static GeoModel buildGeometry(ResourceLocation file, RawGeoModel raw) {
        if (file.equals(GhastFruityYsm.HELD_BLOCK)) {
            removeHeldBlockPlaceholder(file, raw.getMinecraftGeometry()[0].getBones());
        }
        return GeoBuilder.getGeoBuilder().constructGeoModel(RawGeometryTree.parseHierarchy(raw));
    }

    /** 占位立方体与身体共用骨骼，必须在网格合并前按原始坐标识别。 */
    private static void removeHeldBlockPlaceholder(ResourceLocation file, Bone[] bones) {
        Bone owner = null;
        Cube placeholder = null;
        for (Bone bone : bones) {
            if (bone == null || !"Root_spin_M".equals(bone.getName()) || bone.getCubes() == null) continue;
            for (Cube cube : bone.getCubes()) {
                if (cube == null
                        || !Arrays.equals(cube.getOrigin(), new double[] {-8, -12, -28})
                        || !Arrays.equals(cube.getSize(), new double[] {16, 16, 16})) continue;
                if (owner != null) {
                    DawnDuskTerminal.LOGGER.warn("几何文件 {} 中的持块占位立方体不唯一，已保留全部立方体。", file);
                    return;
                }
                owner = bone;
                placeholder = cube;
            }
        }
        if (owner != null) {
            List<Cube> cubes = new ArrayList<>(Arrays.asList(owner.getCubes()));
            cubes.remove(placeholder);
            owner.setCubes(cubes.toArray(Cube[]::new));
        }
    }

    /** 动画，按文件缓存；单条片段解析失败只丢掉那一条 */
    public static AnimationFile animations(ResourceLocation file) {
        return animations(file, YsmPacks::readJson);
    }

    static AnimationFile animations(ResourceLocation file, Function<ResourceLocation, JsonObject> reader) {
        AnimationFile cached = GeckoLibCache.getInstance().getAnimations().get(file);
        if (cached != null) {
            return cached;
        }
        AnimationFile result = new AnimationFile();
        JsonObject json = reader.apply(file);
        if (json != null && json.has("animations") && !json.get("animations").isJsonObject()) {
            DawnDuskTerminal.LOGGER.error("动画文件 {} 的 animations 字段必须是对象。", file);
        } else if (json != null) {
            MolangParser parser = GeckoLibCache.getInstance().parser;
            for (Map.Entry<String, JsonElement> entry : JsonAnimationUtils.getAnimations(json)) {
                String name = entry.getKey();
                try {
                    Animation animation = JsonAnimationUtils.deserializeJsonToAnimation(
                            JsonAnimationUtils.getAnimation(json, name), parser);
                    if (animation != null) {
                        result.putAnimation(name, animation);
                    }
                } catch (ChainedJsonException | RuntimeException error) {
                    DawnDuskTerminal.LOGGER.error("片段 {} 解析失败（{}）：{}", name, file, error.getMessage());
                }
            }
        }
        GeckoLibCache.getInstance().getAnimations().put(file, result);
        return result;
    }

    private static JsonObject readJson(ResourceLocation file) {
        try (Reader reader = new InputStreamReader(open(file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException | RuntimeException error) {
            DawnDuskTerminal.LOGGER.error("JSON 读取失败：{}", file, error);
            return null;
        }
    }

    private static InputStream open(ResourceLocation file) throws IOException {
        Resource resource = Minecraft.getInstance().getResourceManager().getResourceOrThrow(file);
        return resource.open();
    }
}
