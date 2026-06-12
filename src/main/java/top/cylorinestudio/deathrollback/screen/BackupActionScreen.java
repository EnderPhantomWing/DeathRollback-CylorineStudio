package top.cylorinestudio.deathrollback.screen;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import top.cylorinestudio.deathrollback.backup.BackupManager;

import java.nio.file.Path;
import java.util.Objects;

public class BackupActionScreen extends ConfirmScreen {
    private static final Component CREATE_BACKUP_TITLE = Component.translatable("backup_action.create_backup.title");
    private static final String CREATE_BACKUP_BODY_KEY = "backup_action.create_backup.body";

    private static final Component ROLL_BACK_TITLE = Component.translatable("backup_action.roll_back.title");
    private static final String ROLL_BACK_BODY_KEY = "backup_action.roll_back.body";

    private Screen nextScreen;

    protected BackupActionScreen(BooleanConsumer callback, Component title, Component message) {
        super(callback, title, message);
    }

    public static BackupActionScreen create(float health, float threshold, int interval) {
        return new BackupActionScreen(wrapCallback(b -> {
            if (!b) return;
            backup();
        }), CREATE_BACKUP_TITLE, Component.translatable(CREATE_BACKUP_BODY_KEY, health, threshold, interval));
    }

    public static BackupActionScreen rollback(float amount) {
        return new BackupActionScreen(wrapCallback(b -> {
            if (!b) return;
            rollback();
        }), ROLL_BACK_TITLE, Component.translatable(ROLL_BACK_BODY_KEY, amount));
    }

    private static BooleanConsumer wrapCallback(BooleanConsumer callback) {
        return b -> {
            Minecraft client = Minecraft.getInstance();
            if (client.screen instanceof BackupActionScreen screen) {
                client.setScreen(null);
                client.setScreen(screen.nextScreen);
            }
            callback.accept(b);
        };
    }

    public void openOnFinish(Screen screen) {
        this.nextScreen = screen;
    }

    @Override
    public void onClose() {
        super.onClose();
        if (nextScreen != null) {
            this.minecraft.setScreen(nextScreen);
        }
    }

    @Nullable
    public static Path getCurrentWorldPath() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.getSingleplayerServer() == null || client.getSingleplayerServer().isPublished()) return null;
        return BackupManager.toWorldPath(client.getSingleplayerServer().storageSource.getLevelId());
    }

    public static boolean rollback() {
        Minecraft client = Minecraft.getInstance();
        Path worldPath = getCurrentWorldPath();
        if (worldPath == null || !BackupManager.hasBackup(worldPath.getFileName().toString())) return false;

        Objects.requireNonNull(client.level).disconnect(Component.translatable("message.rolling_back"));
        client.disconnect(new GenericMessageScreen(Component.translatable("message.rolling_back")), false);

        try {
            if (!BackupManager.rollback(worldPath)) return false;
            client.createWorldOpenFlows().openWorld(worldPath.getFileName().toString(), () -> {
                client.setScreen(null);
                client.setScreen(new TitleScreen());
            });
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getName() : e.getMessage();
            client.getToastManager().addToast(new SystemToast(
                    SystemToast.SystemToastId.WORLD_BACKUP,
                    Component.translatable("toast.rollback_failed"),
                    Component.literal(message)
            ));
            return false;
        }
        return true;
    }

    public static boolean backup() {
        Path worldPath = getCurrentWorldPath();
        if (worldPath == null) return false;

        Minecraft client = Minecraft.getInstance();
        try {
            Objects.requireNonNull(client.getSingleplayerServer())
                    .execute(() -> client.getSingleplayerServer().saveEverything(false, true, false));
            BackupManager.createBackup(worldPath);
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getName() : e.getMessage();
            client.getToastManager().addToast(new SystemToast(
                    SystemToast.SystemToastId.WORLD_BACKUP,
                    Component.translatable("selectWorld.edit.backupFailed"),
                    Component.literal(message)
            ));
            return false;
        }
        return true;
    }
}
