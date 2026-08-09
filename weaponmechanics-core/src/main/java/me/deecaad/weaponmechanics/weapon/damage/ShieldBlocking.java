package me.deecaad.weaponmechanics.weapon.damage;

import me.deecaad.core.file.SerializeData;
import me.deecaad.core.file.Serializer;
import me.deecaad.core.file.SerializerException;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

/**
 * Controls how weapon damage interacts with a raised shield.
 */
public class ShieldBlocking implements Serializer<ShieldBlocking> {

    public static final ShieldBlocking DEFAULT = new ShieldBlocking(true, false, 120.0, 0, true);

    private boolean stopProjectileWhenBlocked;
    private boolean frontOnly;
    private double blockAngle;
    private int durabilityDamage;
    private boolean onlyWhenProjectileStopped;

    /**
     * Default constructor for serializer.
     */
    public ShieldBlocking() {
    }

    public ShieldBlocking(boolean stopProjectileWhenBlocked, boolean frontOnly, double blockAngle,
        int durabilityDamage, boolean onlyWhenProjectileStopped) {
        this.stopProjectileWhenBlocked = stopProjectileWhenBlocked;
        this.frontOnly = frontOnly;
        this.blockAngle = blockAngle;
        this.durabilityDamage = durabilityDamage;
        this.onlyWhenProjectileStopped = onlyWhenProjectileStopped;
    }

    public boolean shouldStopProjectileWhenBlocked() {
        return stopProjectileWhenBlocked;
    }

    /**
     * Applies configured durability damage to the shield that is actively blocking.
     *
     * @param player The blocking player.
     * @param projectileStopped Whether this block actually stopped a projectile.
     */
    public void damageShield(@NotNull Player player, boolean projectileStopped) {
        if (durabilityDamage <= 0)
            return;

        if (onlyWhenProjectileStopped && !projectileStopped)
            return;

        DamageUtil.damageShield(player, durabilityDamage);
    }

    /**
     * Returns whether this damage source is currently blocked by the victim's shield.
     *
     * @param source The source of the weapon damage.
     * @param victim The entity being damaged.
     * @return Whether the shield modifier should be applied.
     */
    public boolean isBlocking(@NotNull WeaponDamageSource source, @NotNull LivingEntity victim) {
        if (source instanceof MeleeDamageSource meleeSource && meleeSource.isBackStab())
            return false;

        if (!(victim instanceof Player player) || !player.isBlocking())
            return false;

        if (DamageUtil.getBlockingShieldSlot(player) == null)
            return false;

        if (!frontOnly)
            return true;

        Location sourceLocation = getSourceLocation(source);
        return sourceLocation != null && isWithinBlockAngle(player, sourceLocation);
    }

    private Location getSourceLocation(@NotNull WeaponDamageSource source) {
        if (source instanceof ProjectileDamageSource projectileSource)
            return projectileSource.getProjectile().getBukkitLocation();

        return source.getDamageLocation();
    }

    private boolean isWithinBlockAngle(@NotNull Player player, @NotNull Location sourceLocation) {
        Location eyeLocation = player.getEyeLocation();

        Vector facing = eyeLocation.getDirection().setY(0.0);
        if (facing.lengthSquared() == 0.0)
            return true;
        facing.normalize();

        Vector toSource = sourceLocation.toVector().subtract(eyeLocation.toVector()).setY(0.0);
        if (toSource.lengthSquared() == 0.0)
            return true;
        toSource.normalize();

        double threshold = Math.cos(Math.toRadians(blockAngle / 2.0));
        return facing.dot(toSource) >= threshold;
    }

    @Override
    public String getKeyword() {
        return "Shield_Blocking";
    }

    @Override
    public @NotNull ShieldBlocking serialize(@NotNull SerializeData data) throws SerializerException {
        boolean stopProjectileWhenBlocked = data.of("Stop_Projectile_When_Blocked").getBool().orElse(true);
        boolean frontOnly = data.of("Front_Only").getBool().orElse(false);
        double blockAngle = data.of("Block_Angle").assertRange(0.0, 360.0).getDouble().orElse(120.0);
        int durabilityDamage = data.of("Durability.Damage").assertRange(0, null).getInt().orElse(0);
        boolean onlyWhenProjectileStopped = data.of("Durability.Only_When_Projectile_Stopped").getBool().orElse(true);

        return new ShieldBlocking(stopProjectileWhenBlocked, frontOnly, blockAngle, durabilityDamage,
            onlyWhenProjectileStopped);
    }
}
