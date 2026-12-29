package com.bloodlauncher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Parses Mojang's version manifest (version_manifest_v2.json). */
public final class VersionCatalog {
    public static final String MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    public static final class Version {
        public final String id, type, url, sha1;

        Version(String id, String type, String url, String sha1) {
            this.id = id;
            this.type = type;
            this.url = url;
            this.sha1 = sha1;
        }
    }

    public static List<Version> parse(String json) {
        List<Version> out = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (!root.has("versions")) {
            throw new IllegalArgumentException("Manifest has no 'versions' list");
        }
        for (JsonElement element : root.getAsJsonArray("versions")) {
            JsonObject v = element.getAsJsonObject();
            out.add(new Version(text(v, "id"), text(v, "type"), text(v, "url"), text(v, "sha1")));
        }
        return Collections.unmodifiableList(out);
    }

    static String text(JsonObject object, String key) {
        if (!object.has(key)) {
            throw new IllegalArgumentException("Missing field '" + key + "'");
        }
        return object.get(key).getAsString();
    }
}
