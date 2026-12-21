package net.to0pa.tab_assembler.client.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.to0pa.tab_assembler.TabAssembler;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class ModrinthTagResolver {
    public record ModrinthProjectTags(Set<String> primary, Set<String> additional) {
        public boolean isEmpty() {
            return primary.isEmpty() && additional.isEmpty();
        }
    }

    private static final String API_BASE = "https://api.modrinth.com/v2";
    private static final String USER_AGENT = "To0pa/TabAssembler/0.1.0";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final int MAX_SLUG_FALLBACKS = 20;

    private static final Map<String, ModrinthProjectTags> SESSION_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> SESSION_MISSES = ConcurrentHashMap.newKeySet();

    private ModrinthTagResolver() {
    }

    public static @Nullable ModrinthProjectTags cached(String modId) {
        return SESSION_CACHE.get(modId);
    }

    public static CompletableFuture<Map<String, ModrinthProjectTags>> resolveAsync(Set<String> modIds) {
        Set<String> toLookup = new HashSet<>();
        Map<String, ModrinthProjectTags> initial = new HashMap<>();
        for (String modId : modIds) {
            if ("minecraft".equals(modId) || TabAssembler.MOD_ID.equals(modId)) {
                continue;
            }
            ModrinthProjectTags cached = SESSION_CACHE.get(modId);
            if (cached != null) {
                initial.put(modId, cached);
            } else if (!SESSION_MISSES.contains(modId)) {
                toLookup.add(modId);
            }
        }
        if (toLookup.isEmpty()) {
            return CompletableFuture.completedFuture(initial);
        }

        return CompletableFuture.supplyAsync(() -> {
            Map<String, ModrinthProjectTags> result = new HashMap<>(initial);
            try {
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(TIMEOUT)
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build();

                // 1. Batch lookup by SHA-512 hash of each mod's jar file
                Map<String, String> hashToModId = new HashMap<>();
                for (String modId : toLookup) {
                    Path jar = ModFileLocator.findModJar(modId);
                    if (jar != null) {
                        String hash = sha512Hex(jar);
                        if (hash != null) {
                            hashToModId.put(hash, modId);
                        }
                    }
                }

                Map<String, String> modIdToProjectId = new HashMap<>();
                if (!hashToModId.isEmpty()) {
                    queryVersionFiles(client, hashToModId, modIdToProjectId);
                }

                if (!modIdToProjectId.isEmpty()) {
                    Map<String, ModrinthProjectTags> projectTags = queryProjectsBatch(client, new HashSet<>(modIdToProjectId.values()));
                    for (Map.Entry<String, String> entry : modIdToProjectId.entrySet()) {
                        ModrinthProjectTags tags = projectTags.get(entry.getValue());
                        if (tags != null && !tags.isEmpty()) {
                            result.put(entry.getKey(), tags);
                            SESSION_CACHE.put(entry.getKey(), tags);
                        }
                    }
                }

                // 2. Fallback lookup by modId / hyphenated slug for jars not matched by hash (e.g. CurseForge or dev builds)
                int fallbackCount = 0;
                for (String modId : toLookup) {
                    if (result.containsKey(modId)) {
                        continue;
                    }
                    if (fallbackCount >= MAX_SLUG_FALLBACKS) {
                        break;
                    }
                    fallbackCount++;
                    ModrinthProjectTags tags = queryProjectBySlug(client, modId);
                    if (tags == null && modId.contains("_")) {
                        tags = queryProjectBySlug(client, modId.replace('_', '-'));
                    }
                    if (tags != null && !tags.isEmpty()) {
                        result.put(modId, tags);
                        SESSION_CACHE.put(modId, tags);
                    } else {
                        SESSION_MISSES.add(modId);
                    }
                }
            } catch (Exception e) {
                TabAssembler.LOGGER.info("Skipping Modrinth tag lookup (offline or API unavailable): {}", e.getMessage());
            }
            return result;
        });
    }

    private static void queryVersionFiles(HttpClient client, Map<String, String> hashToModId,
                                          Map<String, String> outModIdToProjectId) throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        JsonArray hashes = new JsonArray();
        for (String hash : hashToModId.keySet()) {
            hashes.add(hash);
        }
        body.add("hashes", hashes);
        body.addProperty("algorithm", "sha512");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_BASE + "/version_files"))
                .timeout(TIMEOUT)
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            return;
        }
        JsonElement parsed = JsonParser.parseString(response.body());
        if (!parsed.isJsonObject()) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : parsed.getAsJsonObject().entrySet()) {
            String modId = hashToModId.get(entry.getKey().toLowerCase(Locale.ROOT));
            if (modId != null && entry.getValue().isJsonObject()) {
                JsonObject versionObj = entry.getValue().getAsJsonObject();
                if (versionObj.has("project_id") && versionObj.get("project_id").isJsonPrimitive()) {
                    outModIdToProjectId.put(modId, versionObj.get("project_id").getAsString());
                }
            }
        }
    }

    private static Map<String, ModrinthProjectTags> queryProjectsBatch(HttpClient client, Set<String> projectIds)
            throws IOException, InterruptedException {
        if (projectIds.isEmpty()) {
            return Collections.emptyMap();
        }
        JsonArray arr = new JsonArray();
        for (String id : projectIds) {
            arr.add(id);
        }
        String encoded = URLEncoder.encode(arr.toString(), StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_BASE + "/projects?ids=" + encoded))
                .timeout(TIMEOUT)
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            return Collections.emptyMap();
        }
        JsonElement parsed = JsonParser.parseString(response.body());
        if (!parsed.isJsonArray()) {
            return Collections.emptyMap();
        }
        Map<String, ModrinthProjectTags> out = new HashMap<>();
        for (JsonElement elem : parsed.getAsJsonArray()) {
            if (!elem.isJsonObject()) {
                continue;
            }
            JsonObject proj = elem.getAsJsonObject();
            if (!proj.has("id") || !proj.get("id").isJsonPrimitive()) {
                continue;
            }
            ModrinthProjectTags tags = extractTags(proj);
            if (!tags.isEmpty()) {
                out.put(proj.get("id").getAsString(), tags);
            }
        }
        return out;
    }

    private static @Nullable ModrinthProjectTags queryProjectBySlug(HttpClient client, String slug) {
        try {
            String safeSlug = URLEncoder.encode(slug, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_BASE + "/project/" + safeSlug))
                    .timeout(Duration.ofSeconds(3))
                    .header("User-Agent", USER_AGENT)
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return null;
            }
            JsonElement parsed = JsonParser.parseString(response.body());
            if (!parsed.isJsonObject()) {
                return null;
            }
            JsonObject proj = parsed.getAsJsonObject();
            if (proj.has("project_type") && !"mod".equals(proj.get("project_type").getAsString())) {
                return null;
            }
            return extractTags(proj);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static ModrinthProjectTags extractTags(JsonObject project) {
        Set<String> primary = new HashSet<>();
        Set<String> additional = new HashSet<>();
        if (project.has("categories") && project.get("categories").isJsonArray()) {
            for (JsonElement e : project.getAsJsonArray("categories")) {
                if (e.isJsonPrimitive()) {
                    primary.add(e.getAsString().toLowerCase(Locale.ROOT));
                }
            }
        }
        if (project.has("additional_categories") && project.get("additional_categories").isJsonArray()) {
            for (JsonElement e : project.getAsJsonArray("additional_categories")) {
                if (e.isJsonPrimitive()) {
                    String tag = e.getAsString().toLowerCase(Locale.ROOT);
                    if (!primary.contains(tag)) {
                        additional.add(tag);
                    }
                }
            }
        }
        return new ModrinthProjectTags(primary, additional);
    }

    private static @Nullable String sha512Hex(Path path) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-512");
            byte[] buffer = new byte[16384];
            try (InputStream in = Files.newInputStream(path)) {
                int read;
                while ((read = in.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                }
            }
            byte[] hash = digest.digest();
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format(Locale.ROOT, "%02x", b));
            }
            return sb.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            return null;
        }
    }
}
