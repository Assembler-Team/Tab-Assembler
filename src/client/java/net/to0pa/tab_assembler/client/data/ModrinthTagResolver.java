package net.to0pa.tab_assembler.client.data;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.to0pa.tab_assembler.TabAssembler;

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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class ModrinthTagResolver {
    public record ModrinthProjectTags(Set<String> primary, Set<String> additional) {
        public static final ModrinthProjectTags EMPTY = new ModrinthProjectTags(Set.of(), Set.of());

        public boolean isEmpty() {
            return primary.isEmpty() && additional.isEmpty();
        }
    }

    private record VersionFilesRequest(List<String> hashes, String algorithm) {
        static final Codec<VersionFilesRequest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.listOf().fieldOf("hashes").forGetter(VersionFilesRequest::hashes),
                Codec.STRING.fieldOf("algorithm").forGetter(VersionFilesRequest::algorithm)
        ).apply(instance, VersionFilesRequest::new));
    }

    private record ModrinthProject(Optional<String> id, Optional<String> projectType,
                                   List<String> categories, List<String> additionalCategories) {
        static final Codec<ModrinthProject> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("id").forGetter(ModrinthProject::id),
                Codec.STRING.optionalFieldOf("project_type").forGetter(ModrinthProject::projectType),
                Codec.STRING.listOf().optionalFieldOf("categories", List.of())
                        .forGetter(ModrinthProject::categories),
                Codec.STRING.listOf().optionalFieldOf("additional_categories", List.of())
                        .forGetter(ModrinthProject::additionalCategories)
        ).apply(instance, ModrinthProject::new));

        boolean isMod() {
            return projectType.isEmpty() || projectType.get().equals("mod");
        }

        ModrinthProjectTags tags() {
            Set<String> primary = new HashSet<>();
            for (String category : categories) {
                primary.add(category.toLowerCase(Locale.ROOT));
            }
            Set<String> additional = new HashSet<>();
            for (String category : additionalCategories) {
                additional.add(category.toLowerCase(Locale.ROOT));
            }
            additional.removeAll(primary);
            return new ModrinthProjectTags(primary, additional);
        }
    }

    private static final Codec<String> VERSION_PROJECT_ID_CODEC = Codec.STRING.fieldOf("project_id").codec();

    private static final String API_BASE = "https://api.modrinth.com/v2";
    private static final String USER_AGENT = "To0pa/TabAssembler/" + ModFileLocator.modVersion(TabAssembler.MOD_ID);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final int MAX_SLUG_FALLBACKS = 20;

    private static final Map<String, ModrinthProjectTags> SESSION_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> SESSION_MISSES = ConcurrentHashMap.newKeySet();

    private ModrinthTagResolver() {
    }

    public static Optional<ModrinthProjectTags> cached(String modId) {
        return Optional.ofNullable(SESSION_CACHE.get(modId));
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
                    ModFileLocator.findModJar(modId)
                            .flatMap(ModrinthTagResolver::sha512Hex)
                            .ifPresent(hash -> hashToModId.put(hash, modId));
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
                    Optional<ModrinthProjectTags> tags = queryProjectBySlug(client, modId);
                    if (tags.isEmpty() && modId.contains("_")) {
                        tags = queryProjectBySlug(client, modId.replace('_', '-'));
                    }
                    if (tags.isEmpty()) {
                        String nameSlug = slugify(ModFileLocator.readModMeta(modId).displayName());
                        if (!nameSlug.isEmpty() && !nameSlug.equals(modId) && !nameSlug.equals(modId.replace('_', '-'))) {
                            tags = queryProjectBySlug(client, nameSlug);
                        }
                    }
                    if (tags.isPresent() && !tags.get().isEmpty()) {
                        result.put(modId, tags.get());
                        SESSION_CACHE.put(modId, tags.get());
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
        VersionFilesRequest body = new VersionFilesRequest(List.copyOf(hashToModId.keySet()), "sha512");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_BASE + "/version_files"))
                .timeout(TIMEOUT)
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(encode(VersionFilesRequest.CODEC, body), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            return;
        }
        // Each entry is decoded on its own, so one malformed version doesn't discard the others
        parse(Codec.unboundedMap(Codec.STRING, Codec.PASSTHROUGH), response.body()).ifPresent(versions ->
                versions.forEach((hash, version) -> {
                    String modId = hashToModId.get(hash.toLowerCase(Locale.ROOT));
                    if (modId != null) {
                        decode(VERSION_PROJECT_ID_CODEC, version)
                                .ifPresent(projectId -> outModIdToProjectId.put(modId, projectId));
                    }
                }));
    }

    private static Map<String, ModrinthProjectTags> queryProjectsBatch(HttpClient client, Set<String> projectIds)
            throws IOException, InterruptedException {
        if (projectIds.isEmpty()) {
            return Collections.emptyMap();
        }
        String idList = encode(Codec.STRING.listOf(), List.copyOf(projectIds));
        String encoded = URLEncoder.encode(idList, StandardCharsets.UTF_8);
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
        Map<String, ModrinthProjectTags> out = new HashMap<>();
        for (Dynamic<?> element : parse(Codec.PASSTHROUGH.listOf(), response.body()).orElse(List.of())) {
            decode(ModrinthProject.CODEC, element).ifPresent(project -> {
                ModrinthProjectTags tags = project.tags();
                if (project.id().isPresent() && !tags.isEmpty()) {
                    out.put(project.id().get(), tags);
                }
            });
        }
        return out;
    }

    private static String slugify(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        boolean lastDash = true;
        for (int i = 0; i < raw.length(); i++) {
            char c = Character.toLowerCase(raw.charAt(i));
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                sb.append(c);
                lastDash = false;
            } else if (c == '\'' || c == '\u2019') {
                // Drop apostrophes ("Farmer's Delight" -> "farmers-delight", "Alex's Mobs" -> "alexs-mobs")
            } else if (!lastDash) {
                sb.append('-');
                lastDash = true;
            }
        }
        int len = sb.length();
        while (len > 0 && sb.charAt(len - 1) == '-') {
            len--;
        }
        return sb.substring(0, len);
    }

    private static Optional<ModrinthProjectTags> queryProjectBySlug(HttpClient client, String slug) {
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
                return Optional.empty();
            }
            return parse(ModrinthProject.CODEC, response.body())
                    .filter(ModrinthProject::isMod)
                    .map(ModrinthProject::tags);
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private static <T> String encode(Codec<T> codec, T value) throws IOException {
        return codec.encodeStart(JsonOps.INSTANCE, value).result()
                .orElseThrow(() -> new IOException("Could not encode Modrinth request"))
                .toString();
    }

    private static <T> Optional<T> parse(Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result();
    }

    private static <T> Optional<T> decode(Codec<T> codec, Dynamic<?> element) {
        return codec.parse(element).result();
    }

    private static Optional<String> sha512Hex(Path path) {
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
            for (byte hashByte : hash) {
                sb.append(String.format(Locale.ROOT, "%02x", hashByte));
            }
            return Optional.of(sb.toString());
        } catch (IOException | NoSuchAlgorithmException e) {
            return Optional.empty();
        }
    }
}
