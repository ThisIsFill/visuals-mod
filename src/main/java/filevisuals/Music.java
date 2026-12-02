package filevisuals;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.stream.Stream;

// Музыка в игре: файлы mp3, wav и ogg из папки config/filevisuals-music, плейлисты и скачивание по прямой ссылке.
public final class Music {
    public static final long MAX_DOWNLOAD = 80L * 1024 * 1024;
    private static final Gson GSON = new Gson();
    private static final Random RANDOM = new Random();

    private static List<Path> cache;
    private static Map<String, List<String>> playlists;

    public static volatile String status = "";
    private static volatile String nowName = "";
    private static volatile boolean playing, paused;
    private static volatile long elapsedMs, lengthMs;
    private static volatile int generation;     // новый запуск отменяет старый
    private static Thread worker;

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("filevisuals-music");
    }

    private static boolean supported(String name) {
        String s = name.toLowerCase(Locale.ROOT);
        return s.endsWith(".mp3") || s.endsWith(".wav") || s.endsWith(".ogg");
    }

    // ---------- файлы ----------

    public static List<Path> tracks() {
        if (cache != null) return cache;
        List<Path> out = new ArrayList<>();
        try {
            Files.createDirectories(folder());
            try (Stream<Path> files = Files.list(folder())) {
                files.filter(p -> Files.isRegularFile(p) && supported(p.getFileName().toString())).forEach(out::add);
            }
        } catch (IOException e) {
            System.err.println("FileVisuals: " + e);
        }
        out.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
        cache = out;
        return out;
    }

    public static void refresh() {
        cache = null;
    }

    public static String title(Path p) {
        String s = p.getFileName().toString();
        return s.substring(0, s.lastIndexOf('.'));
    }

    // ---------- плейлисты ----------

    private static Path playlistFile() {
        return folder().resolve("playlists.json");
    }

    public static Map<String, List<String>> playlists() {
        if (playlists != null) return playlists;
        playlists = new LinkedHashMap<>();
        try {
            if (Files.exists(playlistFile())) {
                Map<String, List<String>> read = GSON.fromJson(Files.readString(playlistFile(), StandardCharsets.UTF_8),
                        new TypeToken<LinkedHashMap<String, List<String>>>() {
                        }.getType());
                if (read != null) read.forEach((k, v) -> {
                    if (k != null && v != null) playlists.put(k, new ArrayList<>(v));
                });
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("FileVisuals: плейлисты повреждены: " + e);
        }
        return playlists;
    }

    private static void savePlaylists() {
        try {
            Files.createDirectories(folder());
            Files.writeString(playlistFile(), GSON.toJson(playlists()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("FileVisuals: " + e);
        }
    }

    public static boolean createPlaylist(String name) {
        String clean = ConfigStore.clean(name);
        if (clean.isEmpty() || playlists().containsKey(clean) || playlists().size() >= 30) return false;
        playlists().put(clean, new ArrayList<>());
        Config.get().musicPlaylist = clean;
        savePlaylists();
        return true;
    }

    public static void deletePlaylist(String name) {
        playlists().remove(name);
        if (Config.get().musicPlaylist.equals(name)) Config.get().musicPlaylist = "";
        savePlaylists();
    }

    public static void addToPlaylist(String playlist, Path track) {
        List<String> list = playlists().get(playlist);
        String name = track.getFileName().toString();
        if (list != null && !list.contains(name)) {
            list.add(name);
            savePlaylists();
        }
    }

    public static void removeFromPlaylist(String playlist, String fileName) {
        List<String> list = playlists().get(playlist);
        if (list != null && list.remove(fileName)) savePlaylists();
    }

    // что показывать и играть: выбранный плейлист или все файлы
    public static List<Path> queue() {
        String selected = Config.get().musicPlaylist;
        List<String> names = playlists().get(selected);
        if (names == null) return tracks();
        List<Path> out = new ArrayList<>();
        for (String name : names) {
            for (Path p : tracks()) if (p.getFileName().toString().equals(name)) out.add(p);
        }
        return out;
    }

    // ---------- управление ----------

    public static boolean isPlaying() {
        return playing;
    }

    public static boolean isPaused() {
        return paused;
    }

    public static String now() {
        return nowName;
    }

    public static long elapsed() {
        return elapsedMs;
    }

    public static long length() {
        return lengthMs;
    }

    public static void pause() {
        if (playing) paused = !paused;
    }

    public static void stop() {
        generation++;
        playing = false;
        paused = false;
        nowName = "";
    }

    public static void play(Path track) {
        int mine = ++generation;
        nowName = title(track);
        elapsedMs = 0;
        lengthMs = 0;
        playing = true;
        paused = false;
        status = "";
        worker = new Thread(() -> run(track, mine), "FileVisuals-music");
        worker.setDaemon(true);
        worker.start();
    }

    public static void next(int step) {
        List<Path> queue = queue();
        if (queue.isEmpty()) {
            stop();
            return;
        }
        int at = -1;
        for (int i = 0; i < queue.size(); i++) if (title(queue.get(i)).equals(nowName)) at = i;
        int to = Config.get().musicShuffle && queue.size() > 1 ? RANDOM.nextInt(queue.size()) : Math.floorMod(at + step, queue.size());
        play(queue.get(to));
    }

    // звук для текущего запуска: false, если его уже заменили другим
    private static void run(Path track, int mine) {
        boolean finished = false;
        try {
            finished = decodeAndPlay(track, mine);
        } catch (Throwable e) {
            status = "Не удалось проиграть: " + e.getClass().getSimpleName();
            System.err.println("FileVisuals: музыка: " + e);
        }
        if (mine != generation) return;
        playing = false;
        if (finished) {
            // следующий трек, на последнем стоп (или по кругу при повторе)
            List<Path> queue = queue();
            boolean last = !queue.isEmpty() && title(queue.get(queue.size() - 1)).equals(nowName);
            if (!queue.isEmpty() && (!last || Config.get().musicRepeat || Config.get().musicShuffle)) {
                next(1);
            } else {
                nowName = "";
            }
        }
    }

    private interface Source {
        // читает следующий блок 16-битных отсчётов (интерлив), null в конце
        short[] read() throws Exception;

        int rate();

        int channels();

        long length();

        void close();
    }

    private static boolean decodeAndPlay(Path track, int mine) throws Exception {
        Source source = open(track);
        SourceDataLine line = null;
        try {
            AudioFormat format = new AudioFormat(source.rate(), 16, source.channels(), true, false);
            line = AudioSystem.getSourceDataLine(format);
            line.open(format, 32768);
            line.start();
            lengthMs = source.length();
            long frames = 0;
            short[] block;
            while (mine == generation && (block = source.read()) != null) {
                while (paused && mine == generation) Thread.sleep(50);
                if (mine != generation) return false;
                float volume = Config.get().musicVolume;
                byte[] bytes = new byte[block.length * 2];
                for (int i = 0; i < block.length; i++) {
                    int v = (int) (block[i] * volume * volume);   // квадрат: громкость на слух плавнее
                    bytes[i * 2] = (byte) v;
                    bytes[i * 2 + 1] = (byte) (v >> 8);
                }
                line.write(bytes, 0, bytes.length);
                frames += block.length / source.channels();
                elapsedMs = frames * 1000L / source.rate();
            }
            if (mine == generation) line.drain();
            return mine == generation;
        } finally {
            if (line != null) {
                line.stop();
                line.close();
            }
            source.close();
        }
    }

    private static Source open(Path track) throws Exception {
        String name = track.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".mp3")) return new Mp3(track);
        if (name.endsWith(".ogg")) return new Ogg(track);
        return new Wav(track);
    }

    private static final class Wav implements Source {
        private final AudioInputStream in;
        private final AudioFormat format;
        private final long length;

        Wav(Path path) throws Exception {
            AudioInputStream raw = AudioSystem.getAudioInputStream(new BufferedInputStream(Files.newInputStream(path)));
            AudioFormat base = raw.getFormat();
            format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, base.getSampleRate(), 16, base.getChannels(),
                    base.getChannels() * 2, base.getSampleRate(), false);
            in = AudioSystem.getAudioInputStream(format, raw);
            length = raw.getFrameLength() > 0 ? (long) (raw.getFrameLength() * 1000L / base.getSampleRate()) : 0;
        }

        public short[] read() throws IOException {
            byte[] buffer = new byte[8192];
            int n = in.readNBytes(buffer, 0, buffer.length);
            if (n <= 0) return null;
            short[] out = new short[n / 2];
            for (int i = 0; i < out.length; i++) out[i] = (short) ((buffer[i * 2] & 0xFF) | (buffer[i * 2 + 1] << 8));
            return out;
        }

        public int rate() {
            return (int) format.getSampleRate();
        }

        public int channels() {
            return format.getChannels();
        }

        public long length() {
            return length;
        }

        public void close() {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static final class Mp3 implements Source {
        private final InputStream stream;
        private final javazoom.jl.decoder.Bitstream bits;
        private final javazoom.jl.decoder.Decoder decoder = new javazoom.jl.decoder.Decoder();
        private javazoom.jl.decoder.SampleBuffer first;
        private long length;

        Mp3(Path path) throws Exception {
            stream = new BufferedInputStream(Files.newInputStream(path));
            bits = new javazoom.jl.decoder.Bitstream(stream);
            javazoom.jl.decoder.Header header = bits.readFrame();
            if (header == null) throw new IOException("пустой mp3");
            length = (long) header.total_ms((int) Math.min(Integer.MAX_VALUE, Files.size(path)));
            first = (javazoom.jl.decoder.SampleBuffer) decoder.decodeFrame(header, bits);
            bits.closeFrame();
        }

        public short[] read() throws Exception {
            javazoom.jl.decoder.SampleBuffer out = first;
            first = null;
            if (out == null) {
                javazoom.jl.decoder.Header header = bits.readFrame();
                if (header == null) return null;
                out = (javazoom.jl.decoder.SampleBuffer) decoder.decodeFrame(header, bits);
                bits.closeFrame();
            }
            short[] copy = new short[out.getBufferLength()];
            System.arraycopy(out.getBuffer(), 0, copy, 0, copy.length);
            return copy;
        }

        public int rate() {
            return decoder.getOutputFrequency();
        }

        public int channels() {
            return decoder.getOutputChannels();
        }

        public long length() {
            return length;
        }

        public void close() {
            try {
                bits.close();
                stream.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static final class Ogg implements Source {
        private final java.nio.ShortBuffer pcm;
        private final int rate, channels;
        private final int total;
        private int at = 0;

        Ogg(Path path) throws Exception {
            byte[] file = Files.readAllBytes(path);
            java.nio.ByteBuffer data = org.lwjgl.system.MemoryUtil.memAlloc(file.length);
            java.nio.IntBuffer ch = org.lwjgl.system.MemoryUtil.memAllocInt(1), hz = org.lwjgl.system.MemoryUtil.memAllocInt(1);
            try {
                data.put(file).flip();
                pcm = org.lwjgl.stb.STBVorbis.stb_vorbis_decode_memory(data, ch, hz);
                if (pcm == null) throw new IOException("не удалось прочитать ogg");
                channels = ch.get(0);
                rate = hz.get(0);
                total = pcm.remaining();
            } finally {
                org.lwjgl.system.MemoryUtil.memFree(data);
                org.lwjgl.system.MemoryUtil.memFree(ch);
                org.lwjgl.system.MemoryUtil.memFree(hz);
            }
        }

        public short[] read() {
            if (at >= total) return null;
            int n = Math.min(4096 * channels, total - at);
            short[] out = new short[n];
            pcm.get(at, out);
            at += n;
            return out;
        }

        public int rate() {
            return rate;
        }

        public int channels() {
            return channels;
        }

        public long length() {
            return total / Math.max(1, channels) * 1000L / Math.max(1, rate);
        }

        public void close() {
            org.lwjgl.system.MemoryUtil.memFree(pcm);
        }
    }

    // ---------- скачивание ----------

    // Только прямая ссылка на файл mp3, wav или ogg. Сайты вроде YouTube не поддерживаются.
    public static void download(String link) {
        String text = link == null ? "" : link.trim();
        URI uri;
        try {
            uri = URI.create(text);
        } catch (RuntimeException e) {
            status = "Ссылка записана неверно.";
            return;
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https") || uri.getHost() == null) {
            status = "Нужна ссылка, которая начинается с https://";
            return;
        }
        String path = uri.getPath() == null ? "" : uri.getPath();
        String raw = path.substring(path.lastIndexOf('/') + 1);
        String name = ConfigStore.clean(URLDecoder.decode(raw, StandardCharsets.UTF_8).replaceAll("\\.[^.]*$", ""));
        String ext = raw.contains(".") ? raw.substring(raw.lastIndexOf('.')).toLowerCase(Locale.ROOT) : "";
        if (!supported("x" + ext) || name.isEmpty()) {
            status = "Нужна прямая ссылка на файл .mp3, .wav или .ogg.";
            return;
        }
        status = "Скачиваю " + name + "...";
        Thread t = new Thread(() -> {
            Path target = folder().resolve(name + ext), partial = folder().resolve(name + ext + ".part");
            try {
                Files.createDirectories(folder());
                HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                        .connectTimeout(Duration.ofSeconds(15)).build();
                HttpResponse<InputStream> response = client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(5)).build(),
                        HttpResponse.BodyHandlers.ofInputStream());
                if (response.statusCode() != 200) {
                    status = "Сайт ответил ошибкой " + response.statusCode() + ".";
                    return;
                }
                long size = 0;
                try (InputStream in = response.body(); java.io.OutputStream out = Files.newOutputStream(partial)) {
                    byte[] buffer = new byte[16384];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        size += n;
                        if (size > MAX_DOWNLOAD) {
                            status = "Файл больше 80 МБ, скачивание отменено.";
                            Files.deleteIfExists(partial);
                            return;
                        }
                        out.write(buffer, 0, n);
                    }
                }
                Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
                refresh();
                status = "Скачано: " + name;
            } catch (Exception e) {
                status = "Не удалось скачать.";
                System.err.println("FileVisuals: " + e);
                try {
                    Files.deleteIfExists(partial);
                } catch (IOException ignored) {
                }
            }
        }, "FileVisuals-download");
        t.setDaemon(true);
        t.start();
    }

    public static void openFolder() {
        try {
            Files.createDirectories(folder());
            Util.getOperatingSystem().open(folder());
        } catch (IOException e) {
            status = "Папка: " + folder();
        }
    }

    // две строки для мини-меню
    public static List<String> lines(boolean editing) {
        List<String> out = new ArrayList<>();
        out.add("Музыка");
        if (!playing || nowName.isEmpty()) {
            out.add(editing ? "Название трека" : "Ничего не играет");
        } else {
            out.add(UI.trim(nowName, 150));
            out.add((paused ? "Пауза  " : "") + time(elapsedMs) + (lengthMs > 0 ? " / " + time(lengthMs) : ""));
        }
        return out;
    }

    public static String time(long ms) {
        long s = ms / 1000;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }
}
