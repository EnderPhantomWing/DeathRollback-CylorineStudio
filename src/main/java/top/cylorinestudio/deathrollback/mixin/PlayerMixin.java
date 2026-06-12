package top.cylorinestudio.deathrollback.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cylorinestudio.deathrollback.DeathRollback;
import top.cylorinestudio.deathrollback.backup.BackupManager;
import top.cylorinestudio.deathrollback.config.ModConfig;
import top.cylorinestudio.deathrollback.screen.BackupActionScreen;

import java.nio.file.Path;

@Mixin(Player.class)
public class PlayerMixin {
    @Unique private static long lastShowBackup = 0;

    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/CombatTracker;recordDamage(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void onDamage(ServerLevel world, DamageSource source, float amount, CallbackInfo ci) {
        Player self = (Player) (Object) this;

        float remainingHealth = self.getHealth() - amount;

        Minecraft client = Minecraft.getInstance();
        ModConfig config = DeathRollback.getInstance().getConfig();
        client.execute(() -> {
            Path worldPath = BackupActionScreen.getCurrentWorldPath();
            if (worldPath == null) return;

            if (remainingHealth <= 0) {
                if (!BackupManager.hasBackup(worldPath.getFileName().toString())) return;
                client.setScreen(BackupActionScreen.rollback(amount));
            } else if (remainingHealth < config.backupThreshold) {
                int backupMessageInterval = config.backupMessageInterval;
                if (System.currentTimeMillis() - lastShowBackup < backupMessageInterval * 1000L) return;
                lastShowBackup = System.currentTimeMillis();
                client.setScreen(BackupActionScreen.create(remainingHealth, config.backupThreshold, config.backupMessageInterval));
            }
        });
    }
}
