package me.ulrich.econfig.yaml.file;

import me.ulrich.econfig.yaml.EnumConfigurationDumperOptions;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import static org.junit.Assert.*;

public class YAMLConfigurationFileTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void loadedConfigurationDoesNotHoldSourceFileOpen() throws IOException {
        Path source = folder.newFile("gui.yml").toPath();
        Files.writeString(source, "General:\n  home:\n    slot: 0\n    enabled: true\n");

        YAMLConfiguration configuration = new YAMLConfiguration(source.toFile(), new EnumConfigurationDumperOptions());
        configuration.load();
        assertEquals(0, configuration.get("General.home.slot"));
        assertEquals(true, configuration.get("General.home.enabled"));

        Path replacement = folder.newFile("replacement.yml").toPath();
        Files.writeString(replacement, "General:\n  home:\n    slot: 1\n    enabled: false\n");
        Files.move(replacement, source, StandardCopyOption.REPLACE_EXISTING);

        // The existing object is still usable after replacement and deletion.
        assertEquals(0, configuration.get("General.home.slot"));
        YAMLConfiguration updated = new YAMLConfiguration(source.toFile(), new EnumConfigurationDumperOptions());
        updated.load();
        Files.delete(source);
        assertEquals(1, updated.get("General.home.slot"));
        assertEquals(false, updated.get("General.home.enabled"));
    }

    @Test
    public void repeatedLoadsAndSavesReleaseTheFile() throws IOException {
        Path source = folder.newFile("config.yml").toPath();
        Files.writeString(source, "value: 0\n");
        for (int index = 0; index < 10; index++) {
            YAMLConfiguration configuration = new YAMLConfiguration(source.toFile(), new EnumConfigurationDumperOptions());
            configuration.load();
            assertEquals(index, configuration.get("value"));
            configuration.set("value", index + 1);
            configuration.save();
            Path moved = source.resolveSibling("moved.yml");
            Files.move(source, moved);
            Files.move(moved, source);
        }
        Files.delete(source);
    }

    @Test
    public void invalidYamlBackupDoesNotHoldEitherFileOpen() throws IOException {
        Path source = folder.newFile("invalid.yml").toPath();
        String invalid = "broken: [";
        Files.writeString(source, invalid);
        YAMLConfiguration configuration = new YAMLConfiguration(source.toFile(), new EnumConfigurationDumperOptions());
        configuration.load();

        Path backup;
        try (var entries = Files.list(source.getParent())) {
            backup = entries.filter(path -> path.getFileName().toString().startsWith("invalid.yml_backup_"))
                    .findFirst().orElseThrow();
        }
        assertEquals(invalid, Files.readString(backup));
        Files.delete(backup);
        Files.delete(source);
        assertTrue(configuration.getValues(false).isEmpty());
    }

    @Test
    public void saveReportsIoFailureToCaller() throws IOException {
        Path directory = folder.newFolder("not-a-file").toPath();
        YAMLConfiguration configuration = new YAMLConfiguration(directory.toFile(), new EnumConfigurationDumperOptions());
        configuration.set("value", 1);
        assertThrows(IOException.class, configuration::save);
        assertTrue(Files.isDirectory(directory));
    }
}
