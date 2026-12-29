package com.bloodlauncher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lists the client jar and Java libraries for one version.
 * Desktop native classifiers are skipped: Android needs its own native builds.
 * Game assets (sounds, languages) are not covered yet.
 */
public final class VersionPlan {
    public static final class Artifact {
        public final String path, url, sha1;
        public final long size;

        public Artifact(String path, String url, String sha1, long size) {
            this.path = path;
            this.url = url;
            this.sha1 = sha1;
            this.size = size;
        }
    }

    public static List<Artifact> parse(String versionId, String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        List<Artifact> out = new ArrayList<>();

        JsonObject client = root.getAsJsonObject("downloads").getAsJsonObject("client");
        out.add(artifact("versions/" + versionId + "/" + versionId + ".jar", client));

        if (root.has("libraries")) {
            for (JsonElement element : root.getAsJsonArray("libraries")) {
                JsonObject library = element.getAsJsonObject();
                if (!allowed(library) || !library.has("downloads")) continue;
                JsonObject downloads = library.getAsJsonObject("downloads");
                if (!downloads.has("artifact")) continue;
                JsonObject a = downloads.getAsJsonObject("artifact");
                String path = VersionCatalog.text(a, "path");
                if (path.contains("-natives-")) continue;
                out.add(artifact("libraries/" + path, a));
            }
        }
        return Collections.unmodifiableList(out);
    }

    private static Artifact artifact(String path, JsonObject o) {
        return new Artifact(path, VersionCatalog.text(o, "url"),
                VersionCatalog.text(o, "sha1"), o.get("size").getAsLong());
    }

    /** Mojang rule evaluation, treating the device as Linux with no optional features. */
    static boolean allowed(JsonObject library) {
        if (!library.has("rules")) return true;
        boolean allowed = false;
        for (JsonElement element : library.getAsJsonArray("rules")) {
            JsonObject rule = element.getAsJsonObject();
            if (rule.has("features")) continue;
            if (rule.has("os")) {
                JsonObject os = rule.getAsJsonObject("os");
                if (os.has("name") && !"linux".equals(os.get("name").getAsString())) continue;
                if (os.has("arch")) continue;
            }
            allowed = "allow".equals(VersionCatalog.text(rule, "action"));
        }
        return allowed;
    }
}
