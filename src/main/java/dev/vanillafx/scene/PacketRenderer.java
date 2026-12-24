package dev.vanillafx.scene;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Unico punto que habla el protocolo. Nunca crea entidades en el servidor. */
public final class PacketRenderer {
    /** Contexto "fixed" de ItemDisplay: modelo plano, centrado, como en un marco. */
    private static final byte CONTEXT_FIXED = 8;

    private final MetadataLayout layout = new MetadataLayout(PacketEvents.getAPI().getServerManager()
            .getVersion().isNewerThanOrEquals(ServerVersion.V_1_20_2));
    private long packetsSent;

    public long packetsSent() {
        return packetsSent;
    }

    public int newEntityId() {
        return SpigotReflectionUtil.generateEntityId();
    }

    public void spawn(Player player, int id, Spec s) {
        send(player, new WrapperPlayServerSpawnEntity(id, Optional.of(UUID.randomUUID()),
                s.hitbox() ? EntityTypes.INTERACTION : EntityTypes.ITEM_DISPLAY,
                new Vector3d(s.x(), s.y(), s.z()), 0f, 0f, 0f, 0, Optional.empty()));
        send(player, new WrapperPlayServerEntityMetadata(id, metadata(s, true, 0)));
    }

    public void update(Player player, int id, Spec old, Spec s) {
        if (!old.samePosition(s)) {
            send(player, new WrapperPlayServerEntityTeleport(id,
                    new Vector3d(s.x(), s.y(), s.z()), 0f, 0f, false));
        }
        if (!old.equals(s)) {
            send(player, new WrapperPlayServerEntityMetadata(id, metadata(s, false, s.interpolation())));
        }
    }

    public void destroy(Player player, int... ids) {
        if (ids.length > 0) {
            send(player, new WrapperPlayServerDestroyEntities(ids));
        }
    }

    private List<EntityData<?>> metadata(Spec s, boolean spawning, int interpolation) {
        List<EntityData<?>> data = new ArrayList<>();
        if (s.hitbox()) {
            data.add(new EntityData<>(layout.hitboxWidth(), EntityDataTypes.FLOAT, s.scale().x()));
            data.add(new EntityData<>(layout.hitboxHeight(), EntityDataTypes.FLOAT, s.scale().y()));
            data.add(new EntityData<>(layout.hitboxResponse(), EntityDataTypes.BOOLEAN, true));
            return data;
        }
        data.add(new EntityData<>(layout.interpolationDelay(), EntityDataTypes.INT, 0));
        data.add(new EntityData<>(layout.interpolationDuration(), EntityDataTypes.INT, interpolation));
        if (layout.teleportDuration()) {
            data.add(new EntityData<>(layout.teleportDurationIndex(), EntityDataTypes.INT, interpolation));
        }
        data.add(new EntityData<>(layout.translation(), EntityDataTypes.VECTOR3F, vec(s.translation())));
        data.add(new EntityData<>(layout.scale(), EntityDataTypes.VECTOR3F, vec(s.scale())));
        Quat q = s.rotation();
        data.add(new EntityData<>(layout.leftRotation(), EntityDataTypes.QUATERNION,
                new Quaternion4f(q.x(), q.y(), q.z(), q.w())));
        data.add(new EntityData<>(layout.item(), EntityDataTypes.ITEMSTACK,
                SpigotConversionUtil.fromBukkitItemStack((ItemStack) s.item())));
        if (spawning) {
            data.add(new EntityData<>(layout.itemDisplayContext(), EntityDataTypes.BYTE, CONTEXT_FIXED));
        }
        return data;
    }

    private static Vector3f vec(Vec v) {
        return new Vector3f(v.x(), v.y(), v.z());
    }

    private void send(Player player, PacketWrapper<?> packet) {
        packetsSent++;
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
    }
}
