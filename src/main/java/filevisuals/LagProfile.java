package filevisuals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

// Читает profile.POTATO из шейдерпака и превращает в файл настроек Iris.
public final class LagProfile {
    public static String read(Path pack) throws IOException {
        Properties all = new Properties();
        if (Files.isDirectory(pack)) {
            try (InputStream in = Files.newInputStream(pack.resolve("shaders/shaders.properties"))) {
                all.load(in);
            }
        } else {
            try (ZipFile zip = new ZipFile(pack.toFile(), StandardCharsets.UTF_8)) {
                ZipEntry entry = zip.getEntry("shaders/shaders.properties");
                if (entry == null) return "";
                try (InputStream in = zip.getInputStream(entry)) {
                    all.load(in);
                }
            }
        }
        Map<String, String> options = new LinkedHashMap<>();
        add(all, "POTATO", options, 0);
        StringBuilder out = new StringBuilder();
        options.forEach((key, value) -> out.append(key).append('=').append(value).append('\n'));
        return out.toString();
    }

    private static void add(Properties all, String profile, Map<String, String> options, int depth) {
        String line = all.getProperty("profile." + profile);
        if (line == null || depth > 5) return;
        for (String token : line.trim().split("\\s+")) {
            if (token.startsWith("profile.")) {
                add(all, token.substring(8), options, depth + 1);
            } else if (token.startsWith("!program.") || token.startsWith("program.")) {
                continue;
            } else if (token.startsWith("!")) {
                options.put(token.substring(1), "false");
            } else {
                String[] parts = token.split("[=:]", 2);
                if (!parts[0].isEmpty()) options.put(parts[0], parts.length > 1 ? parts[1] : "true");
            }
        }
    }
}
