package com.fhfelipefh.testmcp.client;

import net.fabricmc.api.ClientModInitializer;

public class TestMcpClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        TestMcpRuntime.start();
    }
}
