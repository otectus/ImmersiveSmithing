package com.otectus.immersivesmithing.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.FilterReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

/**
 * Where the server configuration comes from. {@code config/immersive_smithing-server.toml} (NeoForge's config directory),
 * when it exists at server start, is the one configuration of every world of the installation: shared mode. Without it
 * each world uses its own {@code serverconfig/} file exactly as NeoForge loads it, including the {@code defaultconfigs/}
 * template for new worlds: world mode. The file is the switch, looked at once per server start.
 */
public final class ServerConfigSource {
    public static final String FILE_NAME = ImmersiveSmithing.MOD_ID + "-server.toml";
    static final boolean INTEGRATED_FALLBACK = true;

    public enum Mode {
        WORLD,
        SHARED,
        SHARED_INVALID
    }

    public record Status(Mode mode, @Nullable Path activePath, Path sharedPath, boolean sharedFileExists, @Nullable String lastError) {}

    public record ReloadResult(@Nullable Path path, @Nullable String error) {
        public boolean ok() {
            return error == null;
        }
    }

    private static volatile Mode mode = Mode.WORLD;
    @Nullable
    private static volatile CommentedConfig bound;
    @Nullable
    private static volatile Path sharedPath;
    @Nullable
    private static volatile CommentedFileConfig testWorld;
    @Nullable
    private static volatile ModConfig trackedWorldConfig;
    @Nullable
    private static volatile String startError;
    @Nullable
    private static volatile String reloadError;

    public static void onConfigLoading(ModConfigEvent.Loading event) {
        ModConfig cfg = event.getConfig();
        if (cfg.getModId().equals(ImmersiveSmithing.MOD_ID) && cfg.getType() == ModConfig.Type.SERVER) {
            trackedWorldConfig = cfg;
        }
    }

    public static void onConfigUnloading(ModConfigEvent.Unloading event) {
        ModConfig cfg = event.getConfig();
        if (cfg.getModId().equals(ImmersiveSmithing.MOD_ID) && cfg.getType() == ModConfig.Type.SERVER) {
            if (trackedWorldConfig == cfg) {
                trackedWorldConfig = null;
            }
        }
    }

    /** Applies a raw NightConfig into {@link ServerConfig#SPEC} using NeoForge's {@link IConfigSpec.ILoadedConfig} adapter. */
    public static void accept(@Nullable CommentedConfig config) {
        if (config == null) {
            ServerConfig.SPEC.acceptConfig(null);
            return;
        }
        if (!ServerConfig.SPEC.isCorrect(config)) {
            ServerConfig.SPEC.correct(config);
            if (config instanceof CommentedFileConfig file) {
                file.save();
            }
        }
        ServerConfig.SPEC.acceptConfig(wrapLoadedConfig(config));
    }

    private static IConfigSpec.ILoadedConfig wrapLoadedConfig(CommentedConfig config) {
        Path path = config instanceof CommentedFileConfig file ? file.getNioPath() : null;
        try {
            var ctor = Class.forName("net.neoforged.fml.config.LoadedConfig")
                    .getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
            ctor.setAccessible(true);
            return (IConfigSpec.ILoadedConfig) ctor.newInstance(config, path, trackedWorldConfig);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not adapt NightConfig to NeoForge LoadedConfig", e);
        }
    }

    /** Server start, after NeoForge bound the world file and before anything reads the configuration. */
    public static synchronized void onServerAboutToStart(MinecraftServer server) {
        closeShared();
        testWorld = null;
        select(FMLPaths.CONFIGDIR.get().resolve(FILE_NAME), server.isDedicatedServer());
    }

    private static Status select(Path sharedFile, boolean dedicated) {
        mode = Mode.WORLD;
        sharedPath = sharedFile;
        startError = null;
        reloadError = null;
        if (!Files.exists(sharedFile)) {
            ImmersiveSmithing.LOGGER.info("Immersive Smithing config: source=WORLD path={}", worldPath());
            return status();
        }
        try {
            bind(open(sharedFile));
            mode = Mode.SHARED;
            ImmersiveSmithing.LOGGER.info("Immersive Smithing config: source=SHARED path={} (world file {} inactive)", sharedFile, worldPath());
        } catch (InvalidConfigException e) {
            startError = e.getMessage();
            if (dedicated || !INTEGRATED_FALLBACK) {
                ImmersiveSmithing.LOGGER.error("Immersive Smithing config: the shared config {}. The server will not start.", e.getMessage());
                throw new IllegalStateException("Immersive Smithing: the shared server config " + e.getMessage()
                        + ". Fix or remove the file to start the server.", e);
            }
            mode = Mode.SHARED_INVALID;
            ImmersiveSmithing.LOGGER.error("Immersive Smithing config: source=WORLD path={} because the shared config {}. "
                    + "Fix the shared file and restart the world to use it.", worldPath(), e.getMessage());
        }
        return status();
    }

    public static synchronized ReloadResult reload() {
        CommentedConfig active = activeConfig();
        if (!(active instanceof CommentedFileConfig file)) return new ReloadResult(null, null);
        Path path = mode == Mode.SHARED ? sharedPath() : file.getNioPath();
        try {
            if (mode == Mode.SHARED) {
                bind(open(path));
                file.close();
            } else {
                validate(path);
                file.load();
                accept(file);
            }
            reloadError = null;
            return new ReloadResult(path, null);
        } catch (InvalidConfigException e) {
            reloadError = e.getMessage();
            ImmersiveSmithing.LOGGER.error("Immersive Smithing: reload kept the last good configuration because the config {}", e.getMessage());
            return new ReloadResult(path, e.getMessage());
        } catch (RuntimeException e) {
            reloadError = describe(path, -1, e);
            ImmersiveSmithing.LOGGER.error("Immersive Smithing: reload of {} failed", path, e);
            return new ReloadResult(path, reloadError);
        }
    }

    public static Mode mode() {
        return mode;
    }

    public static Path sharedPath() {
        Path path = sharedPath;
        return path != null ? path : FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    public static Status status() {
        Path shared = sharedPath();
        String error = reloadError != null ? reloadError : startError;
        return new Status(mode, mode == Mode.SHARED ? shared : worldPath(), shared, Files.exists(shared), error);
    }

    @Nullable
    public static CommentedConfig activeConfig() {
        CommentedConfig ours = bound;
        if (ours != null) return ours;
        CommentedFileConfig test = testWorld;
        if (test != null) return test;
        ModConfig world = trackedWorldConfig;
        if (world == null) return null;
        IConfigSpec.ILoadedConfig loaded = world.getLoadedConfig();
        return loaded != null ? loaded.config() : null;
    }

    @Nullable
    public static byte[] effectiveToml() {
        CommentedConfig config = activeConfig();
        if (config == null) return null;
        try {
            return new TomlWriter().writeToString(config).getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            ImmersiveSmithing.LOGGER.error("Immersive Smithing: could not serialise the server config for clients", e);
            return null;
        }
    }

    public static CommentedConfig decode(byte[] toml) {
        return TomlFormat.instance().createParser().parse(new ByteArrayInputStream(toml));
    }

    public static synchronized void reset() {
        closeShared();
        bound = null;
        testWorld = null;
        mode = Mode.WORLD;
        sharedPath = null;
        startError = null;
        reloadError = null;
    }

    public record Snapshot(@Nullable CommentedConfig active, @Nullable CommentedConfig bound, Mode mode, @Nullable Path sharedPath,
                           @Nullable CommentedFileConfig testWorld, @Nullable String startError, @Nullable String reloadError) {}

    public static synchronized Snapshot snapshot() {
        return new Snapshot(activeConfig(), bound, mode, sharedPath, testWorld, startError, reloadError);
    }

    public static synchronized void restore(Snapshot snapshot) {
        closeTestFile(bound, snapshot);
        closeTestFile(testWorld, snapshot);
        bound = snapshot.bound();
        testWorld = snapshot.testWorld();
        mode = snapshot.mode();
        sharedPath = snapshot.sharedPath();
        startError = snapshot.startError();
        reloadError = snapshot.reloadError();
        accept(snapshot.active());
    }

    public static synchronized void bindDetached(CommentedConfig config) {
        accept(config);
        bound = config;
    }

    public static synchronized Status bindForTest(Path sharedFile, Path worldFile) {
        CommentedFileConfig world = fileConfig(worldFile);
        world.load();
        accept(world);
        bound = null;
        testWorld = world;
        return select(sharedFile, false);
    }

    private static void closeTestFile(@Nullable CommentedConfig config, Snapshot snapshot) {
        if (config instanceof CommentedFileConfig file && config != snapshot.bound() && config != snapshot.testWorld()
                && config != snapshot.active()) {
            file.close();
        }
    }

    private static void bind(CommentedFileConfig config) {
        accept(config);
        bound = config;
    }

    private static void closeShared() {
        if (mode == Mode.SHARED && bound instanceof CommentedFileConfig file) file.close();
        if (mode == Mode.SHARED) bound = null;
    }

    private static CommentedFileConfig open(Path path) throws InvalidConfigException {
        validate(path);
        CommentedFileConfig config = fileConfig(path);
        try {
            config.load();
        } catch (RuntimeException e) {
            config.close();
            throw new InvalidConfigException(describe(path, -1, e), e);
        }
        return config;
    }

    private static CommentedFileConfig fileConfig(Path path) {
        return CommentedFileConfig.builder(path).sync().preserveInsertionOrder().autosave().writingMode(WritingMode.REPLACE).build();
    }

    private static void validate(Path path) throws InvalidConfigException {
        String text;
        try {
            text = Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new InvalidConfigException(describe(path, -1, e), e);
        }
        LineCountingReader reader = new LineCountingReader(new StringReader(text));
        try {
            new TomlParser().parse(reader);
        } catch (ParsingException e) {
            throw new InvalidConfigException(describe(path, reader.line(), e), e);
        }
    }

    private static String describe(Path path, int line, Exception e) {
        String what = e instanceof NoSuchFileException ? "the file is missing"
                : String.valueOf(e.getMessage()).replace("\r", "\\r").replace("\n", "\\n");
        return path + (line > 0 ? " (line " + line + ")" : "") + " cannot be read: " + what;
    }

    @Nullable
    private static Path worldPath() {
        CommentedFileConfig test = testWorld;
        if (test != null) return test.getNioPath();
        ModConfig world = trackedWorldConfig;
        if (world == null || world.getLoadedConfig() == null) return null;
        try {
            return world.getFullPath();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static final class InvalidConfigException extends Exception {
        InvalidConfigException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private static final class LineCountingReader extends FilterReader {
        private int newlines;
        private int last = -1;

        LineCountingReader(Reader in) {
            super(in);
        }

        int line() {
            return newlines + 1 - (last == '\n' ? 1 : 0);
        }

        @Override
        public int read() throws IOException {
            int c = super.read();
            if (c == '\n') newlines++;
            if (c >= 0) last = c;
            return c;
        }

        @Override
        public int read(char[] buffer, int offset, int length) throws IOException {
            if (length == 0) return 0;
            int c = read();
            if (c < 0) return -1;
            buffer[offset] = (char) c;
            return 1;
        }
    }

    private ServerConfigSource() {}
}
