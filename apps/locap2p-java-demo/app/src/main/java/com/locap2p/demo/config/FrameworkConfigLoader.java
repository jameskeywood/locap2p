package com.locap2p.demo.config;

import java.io.IOException;
import java.nio.file.Path;

import com.locap2p.demo.json.Json;
import com.locap2p.demo.model.config.FrameworkConfig;

/**
 * Loads the application configuration from a JSON file.
 */
public final class FrameworkConfigLoader {
    private FrameworkConfigLoader() {
    }

    public static FrameworkConfig load(Path path) throws IOException {
        return Json.mapper().readValue(path.toFile(), FrameworkConfig.class);
    }
}
