package com.biznpp.kiaura.aura;

import com.biznpp.kiaura.KiAuraMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

@SuppressWarnings("UnstableApiUsage")
public final class AuraAttachments {
    public static final AttachmentType<AuraData> AURA_DATA = AttachmentRegistry.create(
        KiAuraMod.id("aura_data"),
        builder -> builder
            .initializer(() -> AuraData.EMPTY)
            .persistent(AuraData.CODEC)
            .copyOnDeath()
            .syncWith(AuraData.STREAM_CODEC, AttachmentSyncPredicate.all())
    );

    private AuraAttachments() {}

    public static void register() {
        // Static initializer triggers registration during mod init.
    }

    public static AuraData get(Player player) {
        return player.getAttachedOrCreate(AURA_DATA);
    }

    public static void set(Player player, AuraData data) {
        player.setAttached(AURA_DATA, data);
    }
}
