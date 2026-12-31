package com.movtery.zalithlauncher.game.launch;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class ResolutionCompatibilityTest {
    @Rule public TemporaryFolder game = new TemporaryFolder();
    private final List<String> args = new ArrayList<>();
    private static final String FLAG = "-Dfabric.debug.disableModIds=";

    private File mod(String name, String id, String version) throws Exception {
        File file = new File(game.getRoot(), "mods/" + name);
        Files.createDirectories(file.getParentFile().toPath());
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file.toPath()))) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            String json = "{\"id\":\"" + id + "\",\"version\":\"" + version + "\"}";
            zip.write(json.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    private File pair() throws Exception {
        mod("first.jar", "betterresolution", "1.1.0");
        return mod("second.jar", "resolutionscaler", "1.2.3+mc26.3");
    }

    @Test public void workaroundIsLaunchOnlyAndIdempotent() throws Exception {
        File scaler = pair();
        byte[] original = Files.readAllBytes(scaler.toPath());
        args.add(FLAG + "other");
        assertTrue(ResolutionCompatibility.apply(game.getRoot(), "26.3", args));
        assertEquals(FLAG + "other,resolutionscaler", args.get(0));
        assertFalse(ResolutionCompatibility.apply(game.getRoot(), "26.3", args));
        assertEquals(1, args.size());
        assertArrayEquals(original, Files.readAllBytes(scaler.toPath()));
    }

    @Test public void respectsVersionAndOverride() throws Exception {
        pair();
        assertFalse(ResolutionCompatibility.apply(game.getRoot(), "26.4", args));
        args.add("-Dcubiq.allowStackedScalers=true");
        assertFalse(ResolutionCompatibility.apply(game.getRoot(), "26.3", args));
        args.clear();
        args.add(FLAG + "betterresolution");
        assertFalse(ResolutionCompatibility.apply(game.getRoot(), "26.3", args));
    }

    @Test public void leavesSingleUpdatedOrDisabledModsAlone() throws Exception {
        mod("a.jar", "betterresolution", "1.1.0");
        mod("b.jar.disabled", "resolutionscaler", "1.2.3+mc26.3");
        assertFalse(ResolutionCompatibility.apply(game.getRoot(), "26.3", args));
        mod("c.jar", "resolutionscaler", "1.2.4");
        assertFalse(ResolutionCompatibility.apply(game.getRoot(), "26.3", args));
        assertTrue(args.isEmpty());
    }

    @Test public void handlesPackWithoutCustomArguments() throws Exception {
        pair();
        assertTrue(ResolutionCompatibility.apply(game.getRoot(), "26.3", args));
        assertEquals(FLAG + "resolutionscaler", args.get(0));
    }
}
