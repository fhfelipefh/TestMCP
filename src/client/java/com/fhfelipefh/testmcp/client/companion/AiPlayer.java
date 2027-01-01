package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.core.BlockPos;
import java.util.Set;
import java.util.LinkedHashSet;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class AiPlayer extends ServerPlayer {

    int huntingCreeper = Integer.MIN_VALUE / 2;
    int perchedAt = Integer.MIN_VALUE / 2;

    final Set<BlockPos> stations = new LinkedHashSet<>();

    public AiPlayer(MinecraftServer server, ServerLevel level, GameProfile profile) {
        super(server, level, profile, ClientInformation.createDefault());
    }

    @Override
    public boolean isClientAuthoritative() {
        return false;
    }

    @Override
    protected boolean isLocalClientAuthoritative() {
        return false;
    }

    @Override
    public boolean isEffectiveAi() {
        return true;
    }
}
