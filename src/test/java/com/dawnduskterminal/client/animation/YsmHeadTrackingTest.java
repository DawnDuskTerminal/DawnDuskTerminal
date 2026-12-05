package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoBone;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.model.provider.data.EntityModelData;
import org.joml.Vector3f;

import java.util.List;

public final class YsmHeadTrackingTest {
    public static void main(String[] args) {
        var head = bone("Head", List.of());
        var parent = bone("MHead", List.of(head));
        head.setParent(parent);
        var model = new AnimatedGeoModel(new GeoModel(List.of(parent), null));
        var tracking = new YsmHeadTracking();
        var data = new EntityModelData();
        data.headPitch = -30;
        data.netHeadYaw = 65;
        for (int frame = 0; frame < 8; frame++) {
            tracking.restore();
            check(model.head().getRotationX(), 0.1);
            check(model.head().getRotationY(), 0.2);
            tracking.apply(model.head(), data);
            check(model.head().getRotationX(), 0.1 + Math.toRadians(-30));
            check(model.head().getRotationY(), 0.2 + Math.toRadians(65));
            check(model.head().getRotationZ(), 0.3);
            check(model.bones().get("MHead").getRotationY(), 0.2);
        }
        tracking.restore();
        model.head().setRotationX(-0.4F);
        data.headPitch = 20;
        tracking.apply(model.head(), data);
        check(model.head().getRotationX(), -0.4 + Math.toRadians(20));
    }

    private static GeoBone bone(String name, List<GeoBone> children) {
        return new GeoBone(
                children, name, new Vector3f(), new Vector3f(0.1F, 0.2F, 0.3F), null, null, null, null, null);
    }

    private static void check(float actual, double expected) {
        if (!(Math.abs(actual - expected) < 1.0e-6)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
