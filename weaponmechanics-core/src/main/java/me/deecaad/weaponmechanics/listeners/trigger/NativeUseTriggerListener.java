package me.deecaad.weaponmechanics.listeners.trigger;

import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import me.deecaad.weaponmechanics.WeaponMechanics;
import me.deecaad.weaponmechanics.wrappers.HandData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Clears the main-hand native-use latch when Paper reports that the player released the use key.
 * The full-auto task observes the cleared latch on its next tick and performs its normal shutdown
 * path, including automatic reload and firearm actions.
 */
public final class NativeUseTriggerListener implements Listener {

    @EventHandler
    public void onStopUsingItem(PlayerStopUsingItemEvent event) {
        HandData handData = WeaponMechanics.getInstance()
            .getPlayerWrapper(event.getPlayer())
            .getMainHandData();

        if (handData.isNativeUseActive()) {
            handData.clearNativeUse();
        }
    }
}
