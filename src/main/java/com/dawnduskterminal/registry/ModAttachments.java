package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.network.DeathMotionPayload;
import com.dawnduskterminal.modules.portal.logic.PortalState;
import com.dawnduskterminal.progression.BossProgress;
import com.dawnduskterminal.world.HuiVitals;
import com.mojang.serialization.Codec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.lang.ref.WeakReference;
import java.util.function.Supplier;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, DawnDuskTerminal.MOD_ID);

    public static final Supplier<AttachmentType<BossProgress>> BOSS_PROGRESS = ATTACHMENTS.register(
            "boss_progress",
            () -> AttachmentType.builder(BossProgress::empty)
                    .serialize(BossProgress.CODEC)
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<Boolean>> VISITED_POLAR_DAWN = ATTACHMENTS.register(
            "visited_polar_dawn",
            () -> AttachmentType.builder(() -> false)
                    .serialize(Codec.BOOL)
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<PortalState>> PORTAL_STATE = ATTACHMENTS.register(
            "portal_state",
            () -> AttachmentType.builder(PortalState::empty)
                    .serialize(PortalState.CODEC)
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<HuiVitals>> HUI_VITALS = ATTACHMENTS.register(
            "hui_vitals",
            () -> AttachmentType.builder(HuiVitals::new)
                    .serialize(HuiVitals.CODEC)
                    .sync(HuiVitals.STREAM_CODEC)
                    .build());

    /** 动画由实体持有；不参与存档、同步或死亡复制，也不引用客户端类。 */
    public static final Supplier<AttachmentType<ClientAnimation>> CLIENT_ANIMATION = ATTACHMENTS.register(
            "client_animation",
            () -> AttachmentType.<ClientAnimation>builder(() -> {
                        throw new IllegalStateException("Client animation must be assigned by its renderer");
                    })
                    .build());

    public static final Supplier<AttachmentType<DeathMotionPayload.Pending>> PENDING_DEATH = ATTACHMENTS.register(
            "pending_death",
            () -> AttachmentType.<DeathMotionPayload.Pending>builder(() -> {
                        throw new IllegalStateException("Death route must be assigned by the server");
                    })
                    .build());

    public static final Supplier<AttachmentType<Integer>> TEARS_OF_BLOOD_CENTER_SHOT = ATTACHMENTS.register(
            "tears_of_blood_center_shot", () -> AttachmentType.builder(() -> 0).build());

    /** 离屏实体需要保留动作消费记录，但不应阻止旧渲染器及其直接缓冲区被回收。 */
    public record ClientAnimation(WeakReference<Object> renderer, Object animation) {
        public ClientAnimation(Object renderer, Object animation) {
            this(new WeakReference<>(renderer), animation);
        }
    }

    private ModAttachments() {}

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
    }
}
