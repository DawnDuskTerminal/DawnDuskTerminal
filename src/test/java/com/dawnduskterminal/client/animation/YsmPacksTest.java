package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Bone;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Cube;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.RawGeoModel;
import com.dawnduskterminal.modules.ysm.GhastFruityYsm;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class YsmPacksTest {
    private static final ResourceLocation HELD = GhastFruityYsm.HELD_BLOCK;

    public static void checkHeldBlockGeometry() throws Exception {
        Path assets = Path.of("src/main/resources/assets/dawnduskterminal");
        String json = Files.readString(assets.resolve(HELD.getPath()));
        var raw = Converter.fromJsonString(json);
        Bone body = body(raw);
        Cube[] original = body.getCubes();
        if (original.length != 3) throw new AssertionError("持块原件应当包含两个身体立方体和一个占位立方体。");
        checkMesh(GhastFruityYsm.MAIN.geometry(), raw, original);
        checkMesh(ResourceLocation.fromNamespaceAndPath("other", HELD.getPath()), raw, original);
        checkMesh(HELD.withPath("ysm/other/models/held_block.json"), raw, original);
        Bone root = raw.getMinecraftGeometry()[0].getBones()[0];
        root.setCubes(new Cube[] {original[2]});
        checkMesh(HELD, raw, original[0], original[1]);
        checkMesh(HELD, raw, original[0], original[1]);
        if (root.getCubes()[0] != original[2]) throw new AssertionError("其他骨骼的同形立方体应予保留。");

        raw = Converter.fromJsonString(json);
        body = body(raw);
        Cube[] reloaded = body.getCubes();
        checkMesh(HELD, raw, reloaded[0], reloaded[1]);
        Cube placeholder = reloaded[2];
        body.setCubes(new Cube[] {placeholder, reloaded[0], reloaded[1], original[2]});
        checkMesh(HELD, raw, body.getCubes());
        original[2].getOrigin()[0]++;
        body.setCubes(new Cube[] {placeholder, original[2], reloaded[1], reloaded[0]});
        checkMesh(HELD, raw, original[2], reloaded[1], reloaded[0]);
        placeholder.getSize()[2]++;
        body.setCubes(reloaded);
        checkMesh(HELD, raw, reloaded);
    }

    private static Bone body(RawGeoModel raw) {
        return Arrays.stream(raw.getMinecraftGeometry()[0].getBones())
                .filter(bone -> "Root_spin_M".equals(bone.getName()))
                .findFirst()
                .orElseThrow();
    }

    private static void checkMesh(ResourceLocation file, RawGeoModel raw, Cube... expected) {
        Bone[] bones = raw.getMinecraftGeometry()[0].getBones().clone();
        var model = new AnimatedGeoModel(YsmPacks.buildGeometry(file, raw));
        if (!Arrays.equals(bones, raw.getMinecraftGeometry()[0].getBones())
                || model.bones().size() != bones.length) throw new AssertionError("骨骼或顺序发生变化：" + file);
        if (!Arrays.equals(expected, body(raw).getCubes())) throw new AssertionError("身体立方体或顺序错误：" + file);
        var mesh = model.bones().get("Root_spin_M").geoBone().cubes();
        if (mesh.getCubeCount() != expected.length) throw new AssertionError("身体网格的立方体数量错误：" + file);
    }
}
