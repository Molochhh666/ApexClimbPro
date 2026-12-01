package com.apexclimbpro.game;

public final class VehicleSpec {
    public final int id, wheelCount, unlockPrice;
    public final boolean unlockedByDefault;
    public final String name, vehicleClass, ability, paint;
    public final float bodyWidth, bodyHeight, wheelRadius, engineTorque, topSpeed, suspensionFrequency, dampingRatio, grip, massScale, abilityCooldown;
    public VehicleSpec(int id, String name, String vehicleClass, String paint, int wheelCount, float bodyWidth, float bodyHeight, float wheelRadius, float engineTorque, float topSpeed, float suspensionFrequency, float dampingRatio, float grip, float massScale, float abilityCooldown, String ability, boolean unlockedByDefault, int unlockPrice) {
        this.id=id; this.name=name; this.vehicleClass=vehicleClass; this.paint=paint; this.wheelCount=wheelCount;
        this.bodyWidth=bodyWidth; this.bodyHeight=bodyHeight; this.wheelRadius=wheelRadius; this.engineTorque=engineTorque; this.topSpeed=topSpeed;
        this.suspensionFrequency=suspensionFrequency; this.dampingRatio=dampingRatio; this.grip=grip; this.massScale=massScale; this.abilityCooldown=abilityCooldown; this.ability=ability; this.unlockedByDefault=unlockedByDefault; this.unlockPrice=unlockPrice;
    }
}
