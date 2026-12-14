package net.starkfusion.power;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.JarvisState;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.attachment.ToxicityData;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.logic.JarvisAlert;
import net.starkfusion.logic.JarvisAlertTracker;
import net.starkfusion.logic.JarvisEvent;
import net.starkfusion.network.JarvisAlertPayload;

/**
 * Server side of the JARVIS alerts. Every {@link #INTERVAL} ticks {@link SuitPowerTicker} hands a player here; if the
 * chest piece is in {@link #HAS_JARVIS} (Mark II and up) the battery, icing and toxicity are compared with what JARVIS
 * already said ({@link SFAttachments#JARVIS}) and each new alert is sent to that player only. Taking the suit off
 * forgets the state, so the next suit starts silent from its own readings. Without a reactor there are no power
 * alerts, and the power readings are forgotten until one is back.
 */
public final class JarvisAlerts {
    /** Ticks between JARVIS readings. */
    public static final int INTERVAL = 10;
    /** Chest pieces with JARVIS on board. */
    public static final TagKey<Item> HAS_JARVIS = TagKey.create(Registries.ITEM, StarkFusion.id("has_jarvis"));

    private JarvisAlerts() {
    }

    public static boolean hasJarvis(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).is(HAS_JARVIS);
    }

    /**
     * One JARVIS reading: updates the player's alert state and sends the new alerts to the player if it is a server
     * player. Returns the alerts in the order they were sent, so tests can check them without a client.
     */
    public static List<JarvisAlertPayload> update(Player player) {
        SuitBattery battery = SuitPowerTicker.chestBattery(player);
        if (battery == null || !hasJarvis(player)) {
            if (!player.getData(SFAttachments.JARVIS.get()).equals(JarvisState.INITIAL)) {
                player.setData(SFAttachments.JARVIS.get(), JarvisState.INITIAL);
            }
            return List.of();
        }
        JarvisState state = player.getData(SFAttachments.JARVIS.get());
        boolean first = state.toxicityStage() == JarvisState.UNKNOWN_STAGE;
        List<JarvisAlertPayload> alerts = new ArrayList<>();

        long capacity = ReactorResolver.capacity(ReactorResolver.resolve(player).data().tier());
        JarvisAlertTracker nextPower;
        if (capacity <= 0L) {
            // Without a reactor there is no percent to speak of. Forget the readings, so a reactor that comes back
            // starts silent from its own level instead of replaying every threshold.
            nextPower = JarvisAlertTracker.INITIAL;
        } else {
            boolean onBackup = battery.stored() == 0L && battery.reserve() > 0L;
            JarvisAlertTracker.Result power = state.power().update(battery.percent(capacity), onBackup);
            for (JarvisEvent event : power.events()) {
                alerts.add(JarvisAlertPayload.of(event));
            }
            nextPower = power.next();
        }

        boolean iced = IcingTracker.isIced(player);
        if (iced && !state.iced() && !first) {
            alerts.add(new JarvisAlertPayload(JarvisAlert.ICING, battery.percent(capacity)));
        }

        ToxicityData toxicity = player.getData(SFAttachments.TOXICITY.get());
        int stage = toxicity.stage();
        if (stage > state.toxicityStage() && stage > 0 && !first) {
            alerts.add(new JarvisAlertPayload(JarvisAlert.TOXICITY_STAGE, (int) toxicity.value()));
        }

        JarvisState next = new JarvisState(nextPower, stage, iced);
        if (!next.equals(state)) {
            player.setData(SFAttachments.JARVIS.get(), next);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            for (JarvisAlertPayload alert : alerts) {
                PacketDistributor.sendToPlayer(serverPlayer, alert);
            }
        }
        return alerts;
    }
}
