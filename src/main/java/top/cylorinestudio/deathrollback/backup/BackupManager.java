package top.cylorinestudio.deathrollback.backup;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class BackupManager {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static Path getBackupFilePath(String directoryName) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("DeathRollback").resolve("backups").resolve(directoryName + ".zip");
    }

    public static Path toWorldPath(String worldName) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("saves").resolve(worldName);
    }

    public static void createBackup(Path worldDirectory) throws IOException {
        Path backupFilePath = getBackupFilePath(worldDirectory.getFileName().toString());
        if (Files.exists(backupFilePath)) {
            Files.delete(backupFilePath);
        }
        Files.createDirectories(backupFilePath.getParent());

        try (ZipOutputStream zipOutputStream = new ZipOutputStream(Files.newOutputStream(backupFilePath))) {
            Files.walkFileTree(worldDirectory, new SimpleFileVisitor<>() {
                @Override
                public @NotNull FileVisitResult visitFile(@NotNull Path file, @NotNull BasicFileAttributes attrs) throws IOException {
                    if (file.getFileName().toString().equals("session.lock")) return FileVisitResult.CONTINUE;
                    String relativePath = worldDirectory.relativize(file).toString();
                    ZipEntry entry = new ZipEntry(relativePath);
                    zipOutputStream.putNextEntry(entry);
                    try (InputStream fis = Files.newInputStream(file)) {
                        fis.transferTo(zipOutputStream);
                    }
                    zipOutputStream.closeEntry();
                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }

    public static boolean rollback(Path worldDirectory) throws IOException {
        Path backupFilePath = getBackupFilePath(worldDirectory.getFileName().toString());
        if (!Files.exists(worldDirectory) || !hasBackup(worldDirectory.getFileName().toString())) return false;

        try (ZipInputStream zipInputStream = new ZipInputStream(Files.newInputStream(backupFilePath))) {
            ZipEntry entry;
            while ((entry = zipInputStream.getNextEntry()) != null) {
                String entryName = entry.getName();
                Path destination = worldDirectory.resolve(entryName);
                if (!destination.normalize().startsWith(worldDirectory)) {
                    LOGGER.warn("Suspicious zip entry skipped: {}", entryName);
                    zipInputStream.closeEntry();
                    continue;
                }

                if (entry.isDirectory()) {
                    Files.createDirectories(destination);
                } else {
                    Files.createDirectories(destination.getParent());
                    Files.copy(zipInputStream, destination, StandardCopyOption.REPLACE_EXISTING);
                }

                zipInputStream.closeEntry();
            }
        }

        return true;
    }

    public static boolean deleteBackup(String worldName) throws IOException {
        if (!hasBackup(worldName)) return false;
        Files.delete(getBackupFilePath(worldName));
        return true;
    }

    public static boolean hasBackup(String worldName) {
        return Files.exists(getBackupFilePath(worldName));
    }
}
