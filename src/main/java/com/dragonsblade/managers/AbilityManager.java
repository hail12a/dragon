package com.dragonsblade.managers;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.abilities.DragonBreathAbility;
import com.dragonsblade.abilities.DragonDashAbility;
import com.dragonsblade.abilities.DragonRideAbility;
import com.dragonsblade.abilities.DragonRoarAbility;

/**
 * Holds the singleton instance of each Dragon Blade ability.
 */
public class AbilityManager {

    private final DragonBreathAbility breath;
    private final DragonRoarAbility roar;
    private final DragonDashAbility dash;
    private final DragonRideAbility ride;

    public AbilityManager(DragonsBladePlugin plugin) {
        this.breath = new DragonBreathAbility(plugin);
        this.roar = new DragonRoarAbility(plugin);
        this.dash = new DragonDashAbility(plugin);
        this.ride = new DragonRideAbility(plugin);
    }

    public DragonBreathAbility breath() {
        return breath;
    }

    public DragonRoarAbility roar() {
        return roar;
    }

    public DragonDashAbility dash() {
        return dash;
    }

    public DragonRideAbility ride() {
        return ride;
    }
}
