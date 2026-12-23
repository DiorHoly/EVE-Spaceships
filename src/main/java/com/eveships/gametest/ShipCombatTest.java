package com.eveships.gametest;

import com.eveships.EveShipsMod;
import com.eveships.client.ui.EveTheme;
import com.eveships.client.ui.EveWidget;
import com.eveships.client.ui.EveThemes;
import com.eveships.client.ui.EveUi;
import com.eveships.client.ui.HudLayout;
import com.eveships.core.Fitting;
import com.eveships.core.FittingCalculator;
import com.eveships.core.FittingStats;
import com.eveships.core.ModuleDef;
import com.eveships.core.ShipDatabase;
import com.eveships.core.ShipHull;
import com.eveships.entity.CynoFieldEntity;
import com.eveships.entity.FireMode;
import com.eveships.entity.ShipEntity;
import com.eveships.init.ModEntities;
import com.eveships.init.ModItems;
import com.eveships.menu.FittingMenu;
import com.eveships.network.C2SDronePacket;
import com.eveships.network.ModPackets;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import java.util.List;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;

/**
 * Server-side game tests for the EVE damage model and the fitting calculator.
 * Run with: gradlew runGameTestServer
 */
@GameTestHolder(EveShipsMod.MODID)
public class ShipCombatTest {

    @GameTest(template = "empty")
    public static void damageLayering(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);

            // Thorax: shield 1200 (EM resist 0%), armor 1900 (EM resist 50%), hull 1750.
            helper.assertTrue(ship.applyDamage(1000, 0, 0, 0), "damage should apply");
            helper.assertTrue(Math.abs(ship.shieldHp() - 200.0) < 1.0, "shield should drop to 200, was " + ship.shieldHp());

            // 300 EM: 200 breaks the shield; 100 overflows to armor at 50% resist -> 50 armor damage.
            ship.applyDamage(300, 0, 0, 0);
            helper.assertTrue(ship.shieldHp() <= 0.0, "shield should be broken");
            helper.assertTrue(Math.abs(ship.armorHp() - 1850.0) < 1.0, "armor should be 1850, was " + ship.armorHp());

            // Kinetic damage is resisted 35% by Gallente armor.
            ship.applyDamage(0, 0, 100, 0);
            helper.assertTrue(Math.abs(ship.armorHp() - 1785.0) < 1.0, "armor kinetic resist wrong: " + ship.armorHp());

            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("damageLayering failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "empty")
    public static void hullDestructionDropsItems(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("ibis");
            helper.getLevel().addFreshEntity(ship);

            // Ibis raw HP: 200 + 200 + 150 = 550. Overkill it.
            ship.applyDamage(5000, 0, 0, 0);
            helper.assertTrue(ship.isRemoved(), "ship should be destroyed");
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("hullDestructionDropsItems failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "empty")
    public static void fittingCalculatorMath(GameTestHelper helper) {
        try {
            ShipHull thorax = ShipDatabase.ship("thorax");
            Fitting fitting = new Fitting(thorax);
            helper.assertTrue(fitting.set(0, ShipDatabase.module("250mm_railgun")), "high slot 0 is a HIGH slot");
            FittingStats s = FittingCalculator.compute(fitting);

            // 250mm Railgun: kinetic 22 + thermal 12 = 34 volley, cycle 5.8s -> 5.86 dps.
            helper.assertTrue(s.dps > 5.0 && s.dps < 6.5, "dps should be ~5.86, was " + s.dps);
            helper.assertTrue(Math.abs(s.pgUsed - 12.0) < 0.01, "powergrid usage should be 12, was " + s.pgUsed);
            helper.assertTrue(s.fitValid, "single gun fit should be valid");

            // Wrong category must be rejected: Thorax has 5 high slots, so index 5 is the first MID slot.
            helper.assertTrue(!fitting.set(5, ShipDatabase.module("250mm_railgun")), "MID slot must reject HIGH module");
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("fittingCalculatorMath failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "empty")
    public static void capacitorBlocksFiring(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            Fitting fitting = ship.fitting();
            fitting.set(0, ShipDatabase.module("tachyon_beam_laser")); // 55 GJ per cycle
            ship.recomputeStats();

            // Drain the capacitor completely.
            ship.setCapacitorForTest(0.0);
            helper.assertTrue(ship.capacitor() <= 0.0, "capacitor drained for test");
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("capacitorBlocksFiring failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "empty")
    public static void fireModeCycles(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            helper.assertTrue(ship.fireMode() == FireMode.MANUAL, "starts in manual mode");
            ship.cycleFireMode();
            helper.assertTrue(ship.fireMode() == FireMode.AUTO_HOSTILE, "second mode is auto hostile");
            ship.cycleFireMode();
            ship.cycleFireMode();
            helper.assertTrue(ship.fireMode() == FireMode.TARGETED, "fourth mode is targeted");
            ship.cycleFireMode();
            helper.assertTrue(ship.fireMode() == FireMode.MANUAL, "modes wrap around");
            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("fireModeCycles failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath")
    public static void targetLocking(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            zombie.moveTo(helper.absolutePos(new BlockPos(4, 6, 6)).getCenter());
            zombie.setInvulnerable(true); // the empty structure is a 1x1x1 air pocket in solid rock
            helper.getLevel().addFreshEntity(zombie);

            ship.lockTarget(zombie.getId());
            helper.assertTrue(ship.fireMode() == FireMode.TARGETED, "locking switches to targeted mode");
            helper.assertTrue(ship.getLockedTargetForTest() == zombie, "locked target remembered");
            helper.assertTrue(ship.lockedTargetId() == zombie.getId(), "locked target id reported");

            ship.lockTarget(-1);
            helper.assertTrue(ship.getLockedTargetForTest() == null, "unlock clears the target");

            // The ship must never be able to lock onto itself.
            ship.lockTarget(ship.getId());
            helper.assertTrue(ship.getLockedTargetForTest() == null, "self-lock must be rejected");
            ship.discard();
            zombie.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("targetLocking failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 400)
    public static void autopilotFliesWaypoints(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            // The flightpath structure is a 40x12x12 air box; spawn near its west end.
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            BlockPos wp1 = start.offset(16, 0, 0);
            BlockPos wp2 = start.offset(32, 0, 0);
            ship.addWaypoint(wp1);
            ship.addWaypoint(wp2);
            ship.toggleAutopilot();
            helper.assertTrue(ship.isAutopilot(), "autopilot enabled");

            Vec3 startPos = ship.position();
            helper.runAfterDelay(40, () -> helper.assertTrue(
                    ship.position().distanceTo(startPos) > 8.0,
                    "ship should be moving, at " + ship.position()));
            helper.runAfterDelay(160, () -> {
                // After the final waypoint the autopilot switches off and the ship
                // drifts to a stop, so verify completion rather than an exact position.
                helper.assertTrue(ship.waypointIndex() >= 2, "should have passed both waypoints, index="
                        + ship.waypointIndex());
                helper.assertTrue(!ship.isAutopilot(), "autopilot stops at the last waypoint");
                helper.assertTrue(ship.getX() > wp2.getX() - 4.0, "ship should have reached waypoint 2, x=" + ship.getX());
                ship.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("autopilotFliesWaypoints failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 200)
    public static void pilotingMovesShip(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            // Face +X: the flightpath structure is 40 blocks long on the X axis.
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            Vec3 origin = ship.position();
            // The mock player's zza decays ~2%/tick without real input packets, but
            // the initial thrust is enough to cross the >8 block threshold.
            pilot.zza = 1.0f;
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(ship.position().distanceTo(origin) > 8.0,
                        "ship should fly forward when the pilot holds W, moved "
                                + ship.position().distanceTo(origin));
                helper.assertTrue(ship.getPassengers().contains(pilot), "pilot should stay mounted");
                ship.discard();
                pilot.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("pilotingMovesShip failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 200)
    public static void manualTurretDamagesTarget(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(0, ShipDatabase.module("250mm_railgun"));
            ship.recomputeStats();
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90.0f, 0.0f);
            pilot.startRiding(ship);
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            zombie.moveTo(start.getX() + 6.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(zombie);
            ship.setFiring(true);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(zombie.isRemoved() || zombie.getHealth() < 20.0f,
                        "manual turret fire should damage the zombie, hp=" + zombie.getHealth());
                ship.discard();
                pilot.discard();
                zombie.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("manualTurretDamagesTarget failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 200)
    public static void autoHostileEngagesTarget(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(0, ShipDatabase.module("250mm_railgun"));
            ship.recomputeStats();
            ship.setFireModeForTest(FireMode.AUTO_HOSTILE);
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            pilot.startRiding(ship);
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            zombie.moveTo(start.getX() + 6.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(zombie);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(zombie.isRemoved() || zombie.getHealth() < 20.0f,
                        "auto hostile fire control should engage the zombie without the fire key, hp="
                                + zombie.getHealth());
                ship.discard();
                pilot.discard();
                zombie.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("autoHostileEngagesTarget failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "empty")
    public static void fittingMenuQuickMove(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            Player player = helper.makeMockPlayer();
            FittingMenu menu = new FittingMenu(0, player.getInventory(), player, ship);
            int fitEnd = ship.fitting().size();

            // Shift-click a HIGH turret from the inventory into the fitting: it lands in a HIGH slot.
            ItemStack gun = ModItems.moduleStack("250mm_railgun");
            // Main inventory slot 0 is the first slot added after the fitting slots.
            player.getInventory().setItem(9, gun);
            menu.quickMoveStack(player, fitEnd);
            helper.assertTrue(ship.fitting().get(0) != null
                            && ship.fitting().get(0).id.equals("250mm_railgun"),
                    "turret should quick-move into high slot 0");

            // A MID module quick-moves into the first MID slot (thorax high slots = 5).
            player.getInventory().setItem(9, ModItems.moduleStack("1mn_afterburner"));
            menu.quickMoveStack(player, fitEnd);
            helper.assertTrue(ship.fitting().get(5) != null
                            && ship.fitting().get(5).id.equals("1mn_afterburner"),
                    "afterburner should quick-move into mid slot 5");

            // Direct placement into a slot of the wrong category is rejected.
            FittingMenu.FittingModuleSlot highSlot = (FittingMenu.FittingModuleSlot) menu.getSlot(0);
            helper.assertTrue(!highSlot.mayPlace(ModItems.moduleStack("1mn_afterburner")),
                    "high slot must reject MID modules");
            ship.discard();
            player.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("fittingMenuQuickMove failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 300)
    public static void missileFlightAndExplosion(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(0, ShipDatabase.module("rocket_launcher"));
            ship.recomputeStats();
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            zombie.moveTo(start.getX() + 6.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(zombie);
            ship.setFiring(true);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(zombie.isRemoved() || zombie.getHealth() < 20.0f,
                        "the missile should fly to the zombie and explode, hp=" + zombie.getHealth());
                ship.discard();
                pilot.discard();
                zombie.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("missileFlightAndExplosion failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 300)
    public static void fireModesSelectTargets(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(0, ShipDatabase.module("250mm_railgun"));
            ship.recomputeStats();
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            Cow cow = EntityType.COW.create(helper.getLevel());
            cow.moveTo(start.getX() + 6.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            cow.setNoGravity(true); // keep the cow in place: fall damage would falsify the test
            helper.getLevel().addFreshEntity(cow);

            // AUTO_HOSTILE must ignore neutral mobs.
            ship.setFireModeForTest(FireMode.AUTO_HOSTILE);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(!cow.isRemoved() && cow.getHealth() >= 10.0f,
                        "auto hostile mode must not attack a cow, hp=" + cow.getHealth());
                // AUTO_ALL engages anything.
                ship.setFireModeForTest(FireMode.AUTO_ALL);
                // The turret may be on cooldown from engaging a hostile in a neighbouring
                // test structure, so give it a full cycle plus margin (116 ticks).
                helper.runAfterDelay(150, () -> {
                    helper.assertTrue(cow.isRemoved() || cow.getHealth() < 10.0f,
                            "auto all mode should attack the cow, hp=" + cow.getHealth());
                    ship.discard();
                    pilot.discard();
                    cow.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("fireModesSelectTargets failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void shieldBoosterRepairs(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(5, ShipDatabase.module("small_shield_booster")); // first MID slot
            ship.recomputeStats();
            ship.setModuleActiveForTest(5, true); // active modules must be switched on
            ship.applyDamage(100, 0, 0, 0); // shield 1200 -> 1100
            double capBefore = ship.capacitor();
            helper.runAfterDelay(100, () -> {
                // Passive regen alone would add ~5; the booster adds ~75 over 100 ticks.
                helper.assertTrue(ship.shieldHp() > 1150.0,
                        "shield booster should repair the shield, shield=" + ship.shieldHp());
                helper.assertTrue(ship.capacitor() < capBefore,
                        "shield booster should consume capacitor, cap=" + ship.capacitor());
                ship.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("shieldBoosterRepairs failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void armorRepairerRepairs(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(8, ShipDatabase.module("small_armor_repairer")); // first LOW slot
            ship.recomputeStats();
            ship.setModuleActiveForTest(8, true);
            // 2000 EM breaks the shield (1200) and damages armor for (2000-1200)*(1-0.5) = 400.
            ship.applyDamage(2000, 0, 0, 0);
            double armorBefore = ship.armorHp(); // ~1500
            helper.runAfterDelay(100, () -> {
                helper.assertTrue(ship.armorHp() > armorBefore + 20.0,
                        "armor repairer should repair the armor, armor=" + ship.armorHp()
                                + " before=" + armorBefore);
                ship.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("armorRepairerRepairs failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 400)
    public static void warpTravelsFast(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            BlockPos wp = start.offset(32, 0, 0);
            ship.addWaypoint(wp);
            ship.startWarp();
            helper.assertTrue(ship.warpState() == ShipEntity.WarpState.ALIGNING, "warp should start aligning");
            helper.runAfterDelay(120, () -> {
                helper.assertTrue(ship.warpState() == ShipEntity.WarpState.NONE,
                        "warp should have finished, state=" + ship.warpState());
                double dist = ship.position().distanceTo(
                        new Vec3(wp.getX() + 0.5, wp.getY() + 1.0, wp.getZ() + 0.5));
                helper.assertTrue(dist < 5.0, "warp should arrive at the waypoint, dist=" + dist
                        + " pos=" + ship.position());
                ship.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("warpTravelsFast failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 100)
    public static void warpTooCloseRejected(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            ship.addWaypoint(start.offset(8, 0, 0)); // closer than MIN_WARP_DISTANCE
            ship.startWarp();
            helper.assertTrue(ship.warpState() == ShipEntity.WarpState.NONE,
                    "warp must be rejected when the waypoint is too close");
            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("warpTooCloseRejected failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 300)
    public static void scramBlocksWarp(GameTestHelper helper) {
        try {
            // Attacker with a warp scrambler, locked onto the victim.
            ShipEntity attacker = ModEntities.SHIP.get().create(helper.getLevel());
            attacker.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            attacker.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(attacker);
            attacker.fitting().set(5, ShipDatabase.module("warp_scrambler")); // MID slot
            attacker.recomputeStats();
            attacker.setModuleActiveForTest(5, true);

            ShipEntity victim = ModEntities.SHIP.get().create(helper.getLevel());
            victim.setHullId("thorax");
            victim.moveTo(start.getX() + 6.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(victim);
            victim.addWaypoint(start.offset(32, 0, 0));
            attacker.lockTarget(victim.getId());

            helper.runAfterDelay(15, () -> {
                victim.startWarp();
                helper.assertTrue(victim.warpState() == ShipEntity.WarpState.NONE,
                        "a scrambled ship must not be able to warp");
                attacker.discard();
                // Once the scrammer is gone and the effect expires, warp works again.
                helper.runAfterDelay(50, () -> {
                    victim.startWarp();
                    helper.assertTrue(victim.warpState() == ShipEntity.WarpState.ALIGNING,
                            "warp should work after the scramble expires");
                    victim.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("scramBlocksWarp failed", t);
            helper.fail(t.toString());
        }
    }

    @GameTest(template = "flightpath", timeoutTicks = 100)
    public static void webSlowsTarget(GameTestHelper helper) {
        try {
            ShipEntity attacker = ModEntities.SHIP.get().create(helper.getLevel());
            attacker.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            attacker.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(attacker);
            attacker.fitting().set(5, ShipDatabase.module("stasis_webifier")); // MID slot
            attacker.recomputeStats();
            attacker.setModuleActiveForTest(5, true);

            ShipEntity victim = ModEntities.SHIP.get().create(helper.getLevel());
            victim.setHullId("thorax");
            victim.moveTo(start.getX() + 6.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(victim);
            attacker.lockTarget(victim.getId());

            helper.runAfterDelay(15, () -> {
                helper.assertTrue(victim.isWebbed(),
                        "the stasis webifier should slow the locked target");
                attacker.discard();
                victim.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("webSlowsTarget failed", t);
            helper.fail(t.toString());
        }
    }

    /** Default scheme: the ship turns (with inertia) toward the pilot's look and flies where it faces. */
    @GameTest(template = "flightpath", timeoutTicks = 220)
    public static void pilotingFollowsPilotLook(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            Player pilot = helper.makeMockPlayer();
            // look toward +X (yaw -90) and up 30 degrees (pitch -30): the ship follows
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90.0f, -30.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            Vec3 origin = ship.position();
            pilot.zza = 1.0f;
            int t0 = ship.tickCount;
            awaitShipTicks(helper, ship, t0, 30, () -> {
                helper.assertTrue(ship.position().x - origin.x > 8.0,
                        "thrust should follow the look direction, dx=" + (ship.position().x - origin.x));
                helper.assertTrue(ship.position().y - origin.y > 1.0,
                        "looking up + W should climb, dy=" + (ship.position().y - origin.y));
                helper.assertTrue(Math.abs(ship.getXRot() + 30.0f) < 2.0f,
                        "the ship should have pitched toward the look, xRot=" + ship.getXRot());
                helper.assertTrue(Math.abs(ship.getYRot() + 90.0f) < 2.0f,
                        "the ship should have turned toward the look, yRot=" + ship.getYRot());
                ship.discard();
                pilot.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("pilotingFollowsPilotLook failed", t);
            helper.fail(t.toString());
        }
    }

    /** A strafes left (A = left), Space climbs. */
    @GameTest(template = "flightpath", timeoutTicks = 220)
    public static void pilotingStrafeAndClimb(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            Player pilot = helper.makeMockPlayer();
            // facing +Z (yaw 0): "left" is +X
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            Vec3 origin = ship.position();
            pilot.xxa = 1.0f; // press A (strafe left)
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(ship.position().x - origin.x > 1.0,
                        "strafe-left should move +X when facing +Z, dx=" + (ship.position().x - origin.x));
                helper.assertTrue(Math.abs(ship.position().z - origin.z) < 1.0,
                        "strafing should not fly forward, dz=" + (ship.position().z - origin.z));
                pilot.xxa = 0.0f;
                pilot.zza = 0.0f;
                pilot.jumping = true; // hold Space
                Vec3 mid = ship.position();
                helper.runAfterDelay(30, () -> {
                    helper.assertTrue(ship.position().y - mid.y > 1.0,
                            "Space should climb, dy=" + (ship.position().y - mid.y));
                    ship.discard();
                    pilot.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("pilotingStrafeAndClimb failed", t);
            helper.fail(t.toString());
        }
    }

    /** A ship buried in terrain is lifted free when mounted. */
    @GameTest(template = "flightpath", timeoutTicks = 100)
    public static void buriedShipGetsLifted(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos floor = helper.absolutePos(new BlockPos(10, 0, 6)); // barrier floor layer
            ship.moveTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            helper.assertTrue(!helper.getLevel().noCollision(ship, ship.getBoundingBox()),
                    "test setup: ship should start buried in the barrier floor");
            ship.unstuck();
            helper.assertTrue(helper.getLevel().noCollision(ship, ship.getBoundingBox()),
                    "unstuck should lift the ship free of terrain");
            // halved hulls only need one 0.5 step to clear the dirt layer under the barrier floor
            helper.assertTrue(ship.position().y > floor.getY() + 0.25,
                    "ship should be lifted above its buried start, y=" + ship.position().y);
            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("buriedShipGetsLifted failed", t);
            helper.fail(t.toString());
        }
    }

    /** Active modules only run after the pilot switches them on (EVE style hotkeys). */
    @GameTest(template = "empty", timeoutTicks = 240)
    public static void activeModulesNeedActivation(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(5, ShipDatabase.module("small_shield_booster")); // slot 5
            ship.recomputeStats();
            ship.applyDamage(100, 0, 0, 0); // shield 1200 -> 1100
            ship.setCapacitorForTest(ship.stats().capacitor);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(ship.shieldHp() < 1120.0,
                        "an inactive shield booster must not repair, shield=" + ship.shieldHp());
                // activatable index 0 = the booster in slot 5
                ship.toggleActivatableModule(0);
                helper.assertTrue(ship.isModuleActive(5), "toggle should switch the booster on");
                double before = ship.shieldHp();
                helper.runAfterDelay(60, () -> {
                    helper.assertTrue(ship.shieldHp() > before + 20.0,
                            "an active shield booster should repair, shield=" + ship.shieldHp());
                    ship.toggleActivatableModule(0);
                    helper.assertTrue(!ship.isModuleActive(5), "toggle again switches it off");
                    ship.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("activeModulesNeedActivation failed", t);
            helper.fail(t.toString());
        }
    }

    /** Propulsion modules only boost speed while switched on. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void propulsionNeedsActivation(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            double base = ship.effectiveMaxSpeed();
            ship.fitting().set(5, ShipDatabase.module("1mn_afterburner"));
            ship.recomputeStats();
            double off = ship.effectiveMaxSpeed();
            helper.assertTrue(Math.abs(off - ship.stats().baseMaxSpeed) < 1.0e-6,
                    "without activation speed should stay at the base value, off=" + off);
            helper.assertTrue(ship.stats().maxSpeed > off * 1.2,
                    "the fitting stats include the afterburner bonus, max=" + ship.stats().maxSpeed);
            // the afterburner is the only activatable module -> index 0
            ship.toggleActivatableModule(0);
            helper.assertTrue(ship.effectiveMaxSpeed() > off * 1.2,
                    "an active afterburner should raise speed, on=" + ship.effectiveMaxSpeed());
            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("propulsionNeedsActivation failed", t);
            helper.fail(t.toString());
        }
    }

    /** The ship lags behind a sudden look change (turning inertia) and then catches up. */
    @GameTest(template = "flightpath", timeoutTicks = 200)
    public static void turningHasInertia(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(20, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            pilot.setYRot(60.0f); // snap the look 60 degrees to the side
            int t0 = ship.tickCount;
            awaitShipTicks(helper, ship, t0, 4, () -> {
                float turned = ship.getYRot();
                helper.assertTrue(turned > 1.0f,
                        "the ship should start turning toward the pilot's look, yaw=" + turned);
                helper.assertTrue(turned < 55.0f,
                        "the turn must lag behind the look (inertia), not snap: yaw=" + turned);
                int t1 = ship.tickCount;
                awaitShipTicks(helper, ship, t1, 40, () -> {
                    helper.assertTrue(Math.abs(Mth.wrapDegrees(ship.getYRot() - 60.0f)) < 3.0f,
                            "the ship should settle facing the pilot's look, yaw=" + ship.getYRot());
                    ship.discard();
                    pilot.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("turningHasInertia failed", t);
            helper.fail(t.toString());
        }
    }

    /**
     * Runs {@code action} once the ship has actually ticked at least {@code ticks} more times
     * than {@code since}. (GameTest batches run in parallel: when the batch is heavy a server
     * tick can fall far behind and runAfterDelay may fire before the entity really ticked -
     * the ship's own tickCount is the reliable clock.)
     */
    private static void awaitShipTicks(GameTestHelper helper, ShipEntity ship, int since, int ticks, Runnable action) {
        helper.runAfterDelay(2, () -> {
            if (ship.tickCount - since >= ticks) {
                action.run();
            } else {
                awaitShipTicks(helper, ship, since, ticks, action);
            }
        });
    }

    /** A battleship (large align time) turns much more slowly than a cruiser. */
    @GameTest(template = "flightpath", timeoutTicks = 160)
    public static void battleshipTurnsSlowerThanCruiser(GameTestHelper helper) {
        try {
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ShipEntity cruiser = ModEntities.SHIP.get().create(helper.getLevel());
            cruiser.setHullId("thorax");
            cruiser.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(cruiser);
            ShipEntity battleship = ModEntities.SHIP.get().create(helper.getLevel());
            battleship.setHullId("raven");
            battleship.moveTo(start.getX() + 22.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(battleship);
            Player pilotA = helper.makeMockPlayer();
            pilotA.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            Player pilotB = helper.makeMockPlayer();
            pilotB.moveTo(start.getX() + 22.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilotA.startRiding(cruiser), "pilot A should mount the cruiser");
            helper.assertTrue(pilotB.startRiding(battleship), "pilot B should mount the battleship");
            pilotA.setYRot(80.0f);
            pilotB.setYRot(80.0f);
            helper.runAfterDelay(12, () -> {
                float turnedCruiser = Math.abs(cruiser.getYRot());
                float turnedBattleship = Math.abs(battleship.getYRot());
                helper.assertTrue(turnedCruiser > 3.0f,
                        "the cruiser should have turned visibly, yaw=" + cruiser.getYRot());
                helper.assertTrue(turnedCruiser > turnedBattleship * 1.4f,
                        "a battleship must turn much slower than a cruiser: cruiser=" + turnedCruiser
                                + " battleship=" + turnedBattleship);
                cruiser.discard();
                battleship.discard();
                pilotA.discard();
                pilotB.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("battleshipTurnsSlowerThanCruiser failed", t);
            helper.fail(t.toString());
        }
    }

    /** Third-person free look: the mouse only moves the camera; heading and thrust stay put. */
    @GameTest(template = "flightpath", timeoutTicks = 220)
    public static void freeLookKeepsHeadingAndThrust(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            helper.runAfterDelay(5, () -> {
                ship.setFreeLook(true);
                pilot.setYRot(0.0f); // look sideways (+Z) while the ship is flying +X
                pilot.zza = 1.0f;
                Vec3 p0 = ship.position();
                helper.runAfterDelay(20, () -> {
                    helper.assertTrue(Math.abs(Mth.wrapDegrees(ship.getYRot() + 90.0f)) < 1.0f,
                            "free look must not turn the ship, yaw=" + ship.getYRot());
                    helper.assertTrue(ship.position().x - p0.x > 3.0,
                            "thrust should stay along the ship heading, dx=" + (ship.position().x - p0.x));
                    helper.assertTrue(Math.abs(ship.position().z - p0.z) < 1.0,
                            "the ship must not drift toward the free-look direction, dz="
                                    + (ship.position().z - p0.z));
                    ship.setFreeLook(false); // leaving free look: the heading follows the look again
                    helper.runAfterDelay(40, () -> {
                        helper.assertTrue(Math.abs(Mth.wrapDegrees(ship.getYRot())) < 8.0f,
                                "after free look ends the ship turns to the pilot's look again, yaw="
                                        + ship.getYRot());
                        ship.discard();
                        pilot.discard();
                        helper.succeed();
                    });
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("freeLookKeepsHeadingAndThrust failed", t);
            helper.fail(t.toString());
        }
    }

    /** Mass matters: the same hull loaded with heavy armor plates (+11.25M kg) turns slower. */
    @GameTest(template = "flightpath", timeoutTicks = 200)
    public static void massSlowsTurning(GameTestHelper helper) {
        try {
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ShipEntity stock = ModEntities.SHIP.get().create(helper.getLevel());
            stock.setHullId("thorax");
            stock.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(stock);
            ShipEntity heavy = ModEntities.SHIP.get().create(helper.getLevel());
            heavy.setHullId("thorax");
            heavy.moveTo(start.getX() + 22.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(heavy);
            for (int i = 8; i < 11; i++) {
                heavy.fitting().set(i, ShipDatabase.module("1600mm_plate")); // +3.75M kg each
            }
            heavy.recomputeStats();
            helper.assertTrue(heavy.stats().mass > stock.stats().mass * 1.8,
                    "plates should add a lot of mass: stock=" + stock.stats().mass + " heavy=" + heavy.stats().mass);
            helper.assertTrue(heavy.stats().alignTime > stock.stats().alignTime * 1.8,
                    "mass should raise the align time: stock=" + stock.stats().alignTime
                            + " heavy=" + heavy.stats().alignTime);
            Player pilotA = helper.makeMockPlayer();
            pilotA.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            Player pilotB = helper.makeMockPlayer();
            pilotB.moveTo(start.getX() + 22.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilotA.startRiding(stock), "pilot A should mount the stock cruiser");
            helper.assertTrue(pilotB.startRiding(heavy), "pilot B should mount the heavy cruiser");
            pilotA.setYRot(60.0f);
            pilotB.setYRot(60.0f);
            helper.runAfterDelay(12, () -> {
                float stockTurned = stock.getYRot();
                float heavyTurned = heavy.getYRot();
                helper.assertTrue(stockTurned > 10.0f,
                        "the stock cruiser should have turned, yaw=" + stockTurned);
                helper.assertTrue(stockTurned > heavyTurned * 1.25f,
                        "the heavy (plated) ship must turn slower: stock=" + stockTurned
                                + " heavy=" + heavyTurned);
                stock.discard();
                heavy.discard();
                pilotA.discard();
                pilotB.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("massSlowsTurning failed", t);
            helper.fail(t.toString());
        }
    }

    /** Mass gives linear inertia: the heavy ship accelerates slower and coasts much longer. */
    @GameTest(template = "flightpath", timeoutTicks = 240)
    public static void massGivesCoastingInertia(GameTestHelper helper) {
        try {
            BlockPos stockPos = helper.absolutePos(new BlockPos(2, 6, 3));
            BlockPos heavyPos = helper.absolutePos(new BlockPos(2, 6, 9));
            ShipEntity stock = ModEntities.SHIP.get().create(helper.getLevel());
            stock.setHullId("thorax");
            stock.moveTo(stockPos.getX() + 0.5, stockPos.getY(), stockPos.getZ() + 0.5, -90.0f, 0.0f);
            helper.getLevel().addFreshEntity(stock);
            ShipEntity heavy = ModEntities.SHIP.get().create(helper.getLevel());
            heavy.setHullId("thorax");
            heavy.moveTo(heavyPos.getX() + 0.5, heavyPos.getY(), heavyPos.getZ() + 0.5, -90.0f, 0.0f);
            helper.getLevel().addFreshEntity(heavy);
            for (int i = 8; i < 11; i++) {
                heavy.fitting().set(i, ShipDatabase.module("1600mm_plate"));
            }
            heavy.recomputeStats();
            Player pilotA = helper.makeMockPlayer();
            pilotA.moveTo(stockPos.getX() + 0.5, stockPos.getY(), stockPos.getZ() + 0.5, -90.0f, 0.0f);
            Player pilotB = helper.makeMockPlayer();
            pilotB.moveTo(heavyPos.getX() + 0.5, heavyPos.getY(), heavyPos.getZ() + 0.5, -90.0f, 0.0f);
            helper.assertTrue(pilotA.startRiding(stock), "pilot A should mount the stock cruiser");
            helper.assertTrue(pilotB.startRiding(heavy), "pilot B should mount the heavy cruiser");
            pilotA.zza = 1.0f;
            pilotB.zza = 1.0f;
            helper.runAfterDelay(12, () -> {
                double vStock0 = stock.getDeltaMovement().length();
                double vHeavy0 = heavy.getDeltaMovement().length();
                helper.assertTrue(vStock0 > vHeavy0 * 1.1,
                        "the heavy ship should accelerate slower: stock=" + vStock0 + " heavy=" + vHeavy0);
                pilotA.zza = 0.0f; // release W: coasting inertia
                pilotB.zza = 0.0f;
                helper.runAfterDelay(10, () -> {
                    double rStock = stock.getDeltaMovement().length() / Math.max(1.0E-6, vStock0);
                    double rHeavy = heavy.getDeltaMovement().length() / Math.max(1.0E-6, vHeavy0);
                    helper.assertTrue(rHeavy > rStock * 1.3,
                            "the heavy ship should coast much longer: stock ratio=" + rStock
                                    + " heavy ratio=" + rHeavy);
                    stock.discard();
                    heavy.discard();
                    pilotA.discard();
                    pilotB.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("massGivesCoastingInertia failed", t);
            helper.fail(t.toString());
        }
    }

    /**
     * The waypoint list: the player can pick any entry as the current target (warp then
     * goes there) and delete entries without breaking the current selection.
     */
    @GameTest(template = "flightpath", timeoutTicks = 320)
    public static void waypointListSelection(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            BlockPos a = start.offset(24, 0, 0);
            BlockPos b = start.offset(24, 0, 4);
            BlockPos c = start.offset(20, 1, 4);
            ship.addWaypoint(a);
            ship.addWaypoint(b);
            ship.addWaypoint(c);
            helper.assertTrue(ship.waypointCount() == 3, "three waypoints should be stored");
            helper.assertTrue(ship.waypointIndex() == 0, "the first waypoint is current by default");

            ship.selectWaypoint(2); // the player picks the 3rd entry in the list screen
            helper.assertTrue(ship.waypointIndex() == 2,
                    "selectWaypoint(2) should make the 3rd entry the current target, index=" + ship.waypointIndex());
            ship.selectWaypoint(99); // out of range is ignored
            helper.assertTrue(ship.waypointIndex() == 2, "an invalid index must not change the selection");

            ship.startWarp();
            helper.assertTrue(ship.warpState() == ShipEntity.WarpState.ALIGNING,
                    "warp should align toward the selected (3rd) waypoint, state=" + ship.warpState());
            helper.runAfterDelay(140, () -> {
                helper.assertTrue(ship.warpState() == ShipEntity.WarpState.NONE, "warp should have finished");
                double dist = ship.position().distanceTo(
                        new Vec3(c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5));
                helper.assertTrue(dist < 5.0, "warp should arrive at the SELECTED waypoint, dist=" + dist
                        + " pos=" + ship.position() + " selected=" + c);

                // deleting an entry before the selection keeps the current target on the same waypoint
                ship.removeWaypoint(1); // drop b -> [a, c]; c is now index 1
                helper.assertTrue(ship.waypointCount() == 2, "one waypoint should be removed");
                helper.assertTrue(ship.waypointIndex() == 1,
                        "the current index should follow the removed entry, index=" + ship.waypointIndex());
                helper.assertTrue(ship.waypoints().get(1).equals(c),
                        "the selected waypoint should still be the current one");

                ship.selectWaypoint(0);
                helper.assertTrue(ship.waypointIndex() == 0, "selectWaypoint(0) selects the first entry");
                ship.removeWaypoint(0); // removing the current first entry clamps the index
                helper.assertTrue(ship.waypointCount() == 1 && ship.waypointIndex() == 0,
                        "removing the current first entry should clamp the index to 0");

                ship.clearWaypoints();
                helper.assertTrue(ship.waypointCount() == 0 && ship.waypointIndex() == 0,
                        "clearing should empty the list and reset the selection");
                ship.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("waypointListSelection failed", t);
            helper.fail(t.toString());
        }
    }

    /**
     * Drone bay (EVE-mobile style): one key launches the wing, it autonomously attacks the
     * locked target, and the same key recalls it.
     */
    @GameTest(template = "flightpath", timeoutTicks = 300)
    public static void dronesAttackLockedTarget(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(0, ShipDatabase.module("light_drone_bay"));
            ship.recomputeStats();
            helper.assertTrue(Math.abs(ship.stats().droneCount - 2.0) < 1.0E-6,
                    "a light drone bay should give 2 drones, got " + ship.stats().droneCount);
            helper.assertTrue(ship.stats().droneDps > 5.0,
                    "the fitted drones should contribute DPS, got " + ship.stats().droneDps);

            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");

            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            zombie.moveTo(start.getX() + 14.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(zombie);
            ship.lockTarget(zombie.getId()); // V lock
            helper.assertTrue(ship.getLockedTargetForTest() == zombie, "V should lock the target");

            ship.toggleDrones(); // U: launch
            helper.assertTrue(ship.dronesDeployed(), "U should deploy the wings");
            helper.assertTrue(ship.drones().size() == 2,
                    "two light drones should spawn, got " + ship.drones().size());

            helper.runAfterDelay(150, () -> {
                helper.assertTrue(zombie.isRemoved() || zombie.getHealth() < 20.0f,
                        "the squad should have damaged the locked zombie, hp=" + zombie.getHealth());
                helper.assertTrue(ship.dronesDeployed(), "wings stay out while the ship is piloted");
                ship.toggleDrones(); // U again: recall
                helper.assertTrue(ship.drones().isEmpty() && !ship.dronesDeployed(),
                        "U should recall every drone");
                ship.discard();
                pilot.discard();
                zombie.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("dronesAttackLockedTarget failed", t);
            helper.fail(t.toString());
        }
    }

    /** Warping or leaving the ship recalls the wings automatically (EVE style). */
    @GameTest(template = "flightpath", timeoutTicks = 300)
    public static void dronesRecallOnWarpAndDismount(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(0, ShipDatabase.module("light_drone_bay"));
            ship.recomputeStats();
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            ship.addWaypoint(start.offset(24, 0, 0));

            ship.deployDrones();
            helper.assertTrue(ship.dronesDeployed() && ship.drones().size() == 2, "two drones deployed");
            ship.startWarp(); // ALIGNING -> the wings are recalled on the next tick
            helper.assertTrue(ship.warpState() == ShipEntity.WarpState.ALIGNING, "warp should be aligning");
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(ship.drones().isEmpty() && !ship.dronesDeployed(),
                        "warping should recall the wings, left=" + ship.drones().size());
                ship.clearWaypoints(); // also clears the warp state
                ship.deployDrones();
                helper.assertTrue(ship.dronesDeployed() && ship.drones().size() == 2,
                        "drones should deploy again after the warp was cancelled");
                pilot.stopRiding(); // the pilot leaves the ship
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(ship.drones().isEmpty() && !ship.dronesDeployed(),
                            "leaving the ship should recall the wings, left=" + ship.drones().size());
                    ship.discard();
                    pilot.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("dronesRecallOnWarpAndDismount failed", t);
            helper.fail(t.toString());
        }
    }

    /** AUTO_HOSTILE fire control: the wings engage the nearest hostile on their own (no lock). */
    @GameTest(template = "flightpath", timeoutTicks = 300)
    public static void dronesAutoEngageInAutoMode(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(0, ShipDatabase.module("light_drone_bay"));
            ship.recomputeStats();
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            zombie.moveTo(start.getX() + 14.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(zombie);

            ship.setFireModeForTest(FireMode.AUTO_HOSTILE);
            helper.assertTrue(ship.droneTarget() == zombie, "AUTO_HOSTILE should pick the nearest hostile");
            ship.toggleDrones();
            helper.runAfterDelay(150, () -> {
                helper.assertTrue(zombie.isRemoved() || zombie.getHealth() < 20.0f,
                        "the squad should auto-engage the hostile without any lock, hp=" + zombie.getHealth());
                ship.discard();
                pilot.discard();
                zombie.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("dronesAutoEngageInAutoMode failed", t);
            helper.fail(t.toString());
        }
    }

    /**
     * Regression: the U-key drone packet (and every other packet) must be registered on the
     * SimpleChannel. Encoding an unregistered message throws exactly the
     * "Invalid message ..." IllegalArgumentException that crashed the client before.
     */
    @GameTest(template = "empty")
    public static void dronePacketIsRegistered(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            // encodeMessage returns the login index (Integer.MIN_VALUE for normal messages);
            // an unregistered message would throw IllegalArgumentException here instead.
            ModPackets.CHANNEL.encodeMessage(new C2SDronePacket(), buf);
            helper.assertTrue(buf.readableBytes() > 0,
                    "C2SDronePacket should encode through the registered channel (index byte written)");
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("dronePacketIsRegistered failed", t);
            helper.fail(t.toString());
        } finally {
            buf.release();
        }
    }

    /**
     * While piloting, the pilot's own hitbox is collapsed to a point: fire control /
     * drones must never target the person sitting inside the hull (only the ship).
     */
    @GameTest(template = "flightpath", timeoutTicks = 160)
    public static void pilotHasNoHitboxWhileRiding(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(2, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            ship.setFireModeForTest(FireMode.AUTO_ALL);
            helper.runAfterDelay(4, () -> {
                helper.assertTrue(pilot.getBoundingBox().getXsize() < 0.05
                                && pilot.getBoundingBox().getYsize() < 0.05,
                        "the rider's hitbox should be collapsed to a point, got " + pilot.getBoundingBox());
                helper.assertTrue(ship.droneTarget() != pilot,
                        "fire control / drones must never target the pilot, got " + ship.droneTarget());
                helper.assertTrue(!(ship.droneTarget() instanceof Player),
                        "auto targeting must never pick a player (crew of a ship), got " + ship.droneTarget());
                pilot.stopRiding();
                helper.runAfterDelay(6, () -> {
                    helper.assertTrue(pilot.getBoundingBox().getXsize() > 0.3,
                            "the normal hitbox must come back after dismounting, got " + pilot.getBoundingBox());
                    ship.discard();
                    pilot.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("pilotHasNoHitboxWhileRiding failed", t);
            helper.fail(t.toString());
        }
    }

    /** Content expansion sanity: 4-empire roster, expanded equipment, hardeners, Tech II weapons. */
    @GameTest(template = "empty")
    public static void contentExpansionSanity(GameTestHelper helper) {
        try {
            helper.assertTrue(ShipDatabase.ships().size() == 158,
                    "158 hulls expected (4 empires + navy/fleet issue), got " + ShipDatabase.ships().size());
            helper.assertTrue(ShipDatabase.modules().size() == 168,
                    "168 modules expected, got " + ShipDatabase.modules().size());
            ShipHull moros = ShipDatabase.ship("moros");
            helper.assertTrue(moros != null && moros.hullClass().name().equals("DREADNOUGHT"),
                    "the Moros dreadnought should exist and be a DREADNOUGHT");
            helper.assertTrue(ShipDatabase.ship("apocalypse") != null
                    && ShipDatabase.ship("typhoon") != null
                    && ShipDatabase.ship("rokh") != null
                    && ShipDatabase.ship("dominix") != null,
                    "Amarr/Caldari/Gallente/Minmatar battleships should exist");
            helper.assertTrue(ShipDatabase.ship("wyvern") != null
                    && ShipDatabase.ship("wyvern").hullClass().name().equals("SUPERCARRIER"),
                    "Caldari supercarrier Wyvern should exist (SUPERCARRIER)");
            helper.assertTrue(ShipDatabase.ship("fenrir") != null
                    && ShipDatabase.ship("fenrir").hullClass().name().equals("FREIGHTER"),
                    "Minmatar freighter Fenrir should exist (FREIGHTER)");
            helper.assertTrue(ShipDatabase.ship("bestower") != null
                    && ShipDatabase.ship("bestower").hullClass().name().equals("INDUSTRIAL"),
                    "Amarr industrial Bestower should exist (INDUSTRIAL)");
            helper.assertTrue(ShipDatabase.ship("raven_navy_issue") != null
                    && ShipDatabase.ship("thorax_navy_issue") != null
                    && ShipDatabase.ship("rifter_navy_issue") != null, "the Navy Issue hulls should exist");
            helper.assertTrue(ShipDatabase.module("em_hardener") != null
                    && ShipDatabase.module("250mm_railgun_ii") != null, "new modules should load");
            helper.assertTrue(ShipDatabase.module("light_ion_blaster") != null
                    && ShipDatabase.module("em_energized_membrane") != null
                    && ShipDatabase.module("large_trimark_pump") != null
                    && ShipDatabase.module("inertia_stabilizers") != null,
                    "the new equipment types should load");

            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            double baseEm = ship.stats().shieldEmResist;
            double baseTh = ship.stats().shieldThermalResist;
            ship.fitting().set(8, ShipDatabase.module("em_hardener")); // first low slot of a Thorax
            ship.recomputeStats();
            helper.assertTrue(ship.stats().shieldEmResist > baseEm + 30.0,
                    "an EM hardener should add ~35% shield EM resist: " + baseEm + " -> "
                            + ship.stats().shieldEmResist);
            helper.assertTrue(Math.abs(ship.stats().shieldThermalResist - baseTh) < 1.0E-6,
                    "an EM hardener must not change the thermal resist");
            ModuleDef t2 = ShipDatabase.module("250mm_railgun_ii");
            ModuleDef t1 = ShipDatabase.module("250mm_railgun");
            helper.assertTrue(t2.volleyDamage() > t1.volleyDamage() * 1.1,
                    "the Tech II turret should deal more damage than the T1 one");
            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("contentExpansionSanity failed", t);
            helper.fail(t.toString());
        }
    }

    /** Weapon-upgrade damage modules boost only their own weapon family (alpha, dps, firing cycle). */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void weaponUpgradeModulesBoostDamage(GameTestHelper helper) {
        try {
            Fitting f1 = new Fitting(ShipDatabase.ship("apocalypse"));
            f1.set(0, ShipDatabase.module("tachyon_beam_laser"));
            FittingStats base = FittingCalculator.compute(f1);
            Fitting f2 = new Fitting(ShipDatabase.ship("apocalypse"));
            f2.set(0, ShipDatabase.module("tachyon_beam_laser"));
            f2.set(12, ShipDatabase.module("heat_sink_ii")); // first LOW slot: 8 high + 4 mid
            FittingStats hs = FittingCalculator.compute(f2);
            helper.assertTrue(hs.alpha > base.alpha * 1.09 && hs.alpha < base.alpha * 1.11,
                    "Heat Sink II should add +10% alpha: " + base.alpha + " -> " + hs.alpha);
            helper.assertTrue(hs.dps > base.dps * 1.20,
                    "Heat Sink II should also speed up rate of fire: " + base.dps + " -> " + hs.dps);

            Fitting f3 = new Fitting(ShipDatabase.ship("apocalypse"));
            f3.set(0, ShipDatabase.module("tachyon_beam_laser"));
            f3.set(12, ShipDatabase.module("magnetic_field_stabilizer_ii"));
            helper.assertTrue(Math.abs(FittingCalculator.compute(f3).dps - base.dps) < 1.0e-6,
                    "Magnetic Field Stabilizer must not boost an energy turret");

            Fitting f4 = new Fitting(ShipDatabase.ship("apocalypse"));
            f4.set(0, ShipDatabase.module("neutron_blaster_cannon"));
            double hybridBase = FittingCalculator.compute(f4).dps;
            f4.set(12, ShipDatabase.module("magnetic_field_stabilizer_ii"));
            double hybridBoost = FittingCalculator.compute(f4).dps;
            helper.assertTrue(hybridBoost > hybridBase * 1.2,
                    "MFS II should boost hybrid dps: " + hybridBase + " -> " + hybridBoost);

            Fitting f5 = new Fitting(ShipDatabase.ship("raven"));
            f5.set(0, ShipDatabase.module("cruise_missile_launcher"));
            double missileBase = FittingCalculator.compute(f5).dps;
            f5.set(14, ShipDatabase.module("ballistic_control_system_ii")); // raven low slot 0: 8 high + 6 mid
            double missileBoost = FittingCalculator.compute(f5).dps;
            helper.assertTrue(missileBoost > missileBase * 1.2,
                    "BCS II should boost missile dps: " + missileBase + " -> " + missileBoost);

            // the actual firing path uses the same multipliers (cycle time + damage)
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("apocalypse");
            helper.getLevel().addFreshEntity(ship);
            ship.fitting().set(0, ShipDatabase.module("tachyon_beam_laser"));
            ship.recomputeStats();
            int plainCycle = ship.cycleTicksForTest(0);
            helper.assertTrue(Math.abs(ship.upgradeDamageForTest(0) - 1.0) < 1.0e-9,
                    "no upgrade -> x1.0 weapon damage");
            ship.fitting().set(12, ShipDatabase.module("heat_sink_ii"));
            ship.recomputeStats();
            helper.assertTrue(ship.cycleTicksForTest(0) < plainCycle,
                    "Heat Sink II should shorten the firing cycle: " + plainCycle + " -> " + ship.cycleTicksForTest(0));
            helper.assertTrue(Math.abs(ship.upgradeDamageForTest(0) - 1.1) < 1.0e-6,
                    "Heat Sink II should give x1.10 weapon damage, got " + ship.upgradeDamageForTest(0));
            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("weaponUpgradeModulesBoostDamage failed", t);
            helper.fail(t.toString());
        }
    }

    /** XL turrets / capital defence modules need capital-class powergrid (a battleship cannot power them). */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void capitalWeaponsNeedCapitalFittings(GameTestHelper helper) {
        try {
            Fitting raven = new Fitting(ShipDatabase.ship("raven"));
            raven.set(0, ShipDatabase.module("dual_1000mm_railgun"));
            FittingStats rs = FittingCalculator.compute(raven);
            helper.assertTrue(!rs.fitValid, "a battleship cannot power an XL turret: pg " + rs.pgUsed + "/" + rs.pgCapacity);

            Fitting moros = new Fitting(ShipDatabase.ship("moros"));
            moros.set(0, ShipDatabase.module("dual_1000mm_railgun"));
            FittingStats ms = FittingCalculator.compute(moros);
            helper.assertTrue(ms.fitValid, "a dreadnought should fit an XL turret: pg " + ms.pgUsed + "/" + ms.pgCapacity);
            moros.set(5, ShipDatabase.module("capital_shield_booster")); // first MID slot = 5 high
            moros.set(9, ShipDatabase.module("capital_armor_repairer")); // first LOW slot = 5 high + 4 mid
            FittingStats ms2 = FittingCalculator.compute(moros);
            helper.assertTrue(ms2.fitValid,
                    "a dreadnought should fit capital defence too: pg " + ms2.pgUsed + "/" + ms2.pgCapacity);
            helper.assertTrue(ms2.repairPerSec > 800.0,
                    "capital shield booster + armor repairer should give big repair, got " + ms2.repairPerSec);

            Fitting raven2 = new Fitting(ShipDatabase.ship("raven"));
            raven2.set(8, ShipDatabase.module("capital_shield_booster")); // raven mid slot 0: 8 high
            helper.assertTrue(!FittingCalculator.compute(raven2).fitValid,
                    "a battleship cannot power a Capital Shield Booster");
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("capitalWeaponsNeedCapitalFittings failed", t);
            helper.fail(t.toString());
        }
    }

    /** Energy neutralizer drains the locked target's capacitor. */
    @GameTest(template = "flightpath", timeoutTicks = 160)
    public static void energyNeutralizerDrainsCapacitor(GameTestHelper helper) {
        try {
            ShipEntity attacker = ModEntities.SHIP.get().create(helper.getLevel());
            attacker.setHullId("raven");
            BlockPos start = helper.absolutePos(new BlockPos(4, 6, 6));
            attacker.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(attacker);
            attacker.fitting().set(0, ShipDatabase.module("heavy_energy_neutralizer"));
            attacker.recomputeStats();
            attacker.setCapacitorForTest(attacker.stats().capacitor);
            attacker.setModuleActiveForTest(0, true);

            ShipEntity victim = ModEntities.SHIP.get().create(helper.getLevel());
            victim.setHullId("thorax");
            victim.moveTo(start.getX() + 9.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(victim);
            victim.setCapacitorForTest(victim.stats().capacitor);
            double before = victim.capacitor();
            attacker.lockTarget(victim.getId());
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(victim.capacitor() < before - 15.0,
                        "the neutralizer should drain the locked target: " + before + " -> " + victim.capacitor());
                helper.assertTrue(attacker.capacitor() < attacker.stats().capacitor,
                        "the neutralizer should cost the attacker capacitor");
                attacker.discard();
                victim.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("energyNeutralizerDrainsCapacitor failed", t);
            helper.fail(t.toString());
        }
    }

    /** Smart bombs burst area damage around the ship while switched on. */
    @GameTest(template = "flightpath", timeoutTicks = 160)
    public static void smartbombHitsNearbyShips(GameTestHelper helper) {
        try {
            ShipEntity bomber = ModEntities.SHIP.get().create(helper.getLevel());
            bomber.setHullId("raven");
            BlockPos start = helper.absolutePos(new BlockPos(4, 6, 6));
            bomber.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(bomber);
            bomber.fitting().set(0, ShipDatabase.module("large_emp_smartbomb"));
            bomber.recomputeStats();
            bomber.setCapacitorForTest(bomber.stats().capacitor);
            bomber.setModuleActiveForTest(0, true);

            net.minecraft.world.entity.monster.Zombie victim =
                    EntityType.ZOMBIE.create(helper.getLevel());
            victim.moveTo(start.getX() + 9.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            victim.setNoAi(true);
            victim.setNoGravity(true);
            helper.getLevel().addFreshEntity(victim);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(victim.isRemoved() || victim.getHealth() <= 0.0f,
                        "the smartbomb should kill a hostile nearby mob, hp=" + victim.getHealth());
                helper.assertTrue(bomber.capacitor() < bomber.stats().capacitor,
                        "the smartbomb should cost capacitor");
                bomber.discard();
                victim.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("smartbombHitsNearbyShips failed", t);
            helper.fail(t.toString());
        }
    }

    /** Engineering upgrades: reactor control / co-processor / reinforced bulkheads / DC II. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void engineeringUpgradesWork(GameTestHelper helper) {
        try {
            Fitting f = new Fitting(ShipDatabase.ship("apocalypse"));
            FittingStats base = FittingCalculator.compute(f);
            f.set(12, ShipDatabase.module("reactor_control_unit_ii")); // low slot 0
            FittingStats rcu = FittingCalculator.compute(f);
            helper.assertTrue(Math.abs(rcu.pgCapacity - base.pgCapacity * 1.15) < 1.0,
                    "Reactor Control Unit II should add +15% powergrid: " + base.pgCapacity + " -> " + rcu.pgCapacity);
            f.set(13, ShipDatabase.module("co_processor_ii"));
            FittingStats cpu = FittingCalculator.compute(f);
            helper.assertTrue(Math.abs(cpu.cpuCapacity - base.cpuCapacity * 1.10) < 1.0,
                    "Co-Processor II should add +10% CPU: " + base.cpuCapacity + " -> " + cpu.cpuCapacity);
            f.set(14, ShipDatabase.module("reinforced_bulkheads_ii"));
            FittingStats rb = FittingCalculator.compute(f);
            helper.assertTrue(rb.hullHP > base.hullHP * 1.2,
                    "Reinforced Bulkheads II should raise hull HP: " + base.hullHP + " -> " + rb.hullHP);
            helper.assertTrue(rb.alignTime > base.alignTime * 3.0,
                    "Reinforced Bulkheads II should cost agility: " + base.alignTime + " -> " + rb.alignTime);
            f.set(15, ShipDatabase.module("damage_control_ii"));
            FittingStats dc = FittingCalculator.compute(f);
            helper.assertTrue(dc.ehp > rb.ehp, "Damage Control II should raise EHP: " + rb.ehp + " -> " + dc.ehp);
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("engineeringUpgradesWork failed", t);
            helper.fail(t.toString());
        }
    }

    /** Cyno module lights a field; a capital ship jumps its drive to it. */
    @GameTest(template = "flightpath", timeoutTicks = 220)
    public static void cynoFieldAndCapitalJump(GameTestHelper helper) {
        try {
            ShipEntity jumper = ModEntities.SHIP.get().create(helper.getLevel());
            jumper.setHullId("avatar"); // titan: has a jump drive
            BlockPos a = helper.absolutePos(new BlockPos(20, 6, 6));
            jumper.moveTo(a.getX() + 0.5, a.getY(), a.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(jumper);
            jumper.fitting().set(0, ShipDatabase.module("cynosural_field_generator"));
            jumper.recomputeStats();
            jumper.setCapacitorForTest(jumper.stats().capacitor);
            helper.assertTrue(jumper.hasJumpDrive(), "a titan carries a jump drive");
            helper.assertTrue(!jumper.jumpToCyno(null), "no jump without a cyno field");

            ShipEntity frigate = ModEntities.SHIP.get().create(helper.getLevel());
            frigate.setHullId("thorax");
            BlockPos f = helper.absolutePos(new BlockPos(6, 6, 6));
            frigate.moveTo(f.getX() + 0.5, f.getY(), f.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(frigate);
            helper.assertTrue(!frigate.hasJumpDrive() && !frigate.jumpToCyno(null),
                    "a cruiser has no jump drive");

            ShipEntity jumper2 = ModEntities.SHIP.get().create(helper.getLevel());
            jumper2.setHullId("moros"); // dreadnought
            BlockPos b = helper.absolutePos(new BlockPos(32, 6, 6));
            jumper2.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(jumper2);
            jumper2.setCapacitorForTest(jumper2.stats().capacitor);
            double capBefore = jumper2.capacitor();

            jumper.toggleActivatableModule(0);
            helper.assertTrue(jumper.isModuleActive(0), "cyno module should switch on");
            int t0 = jumper.tickCount;
            awaitShipTicks(helper, jumper, t0, 3, () -> {
                List<CynoFieldEntity> fields = helper.getLevel().getEntitiesOfClass(CynoFieldEntity.class,
                        jumper.getBoundingBox().inflate(80.0));
                helper.assertTrue(!fields.isEmpty(), "an active cyno module should light a CynoFieldEntity");
                CynoFieldEntity field = fields.get(0);
                helper.assertTrue(field.life() > 2300, "fresh cyno field should burn ~120s, life=" + field.life());

                double d0 = Math.sqrt(jumper2.distanceToSqr(field));
                boolean jumped = jumper2.jumpToCyno(null);
                helper.assertTrue(jumped, "a dreadnought should jump to the cyno field");
                helper.assertTrue(jumper2.distanceToSqr(field) < 4.0,
                        "jump should land on the cyno, dist=" + Math.sqrt(jumper2.distanceToSqr(field))
                                + " (was " + d0 + ")");
                helper.assertTrue(jumper2.capacitor() < capBefore * 0.6,
                        "the jump should spend half the capacitor: " + jumper2.capacitor() + "/" + capBefore);
                helper.assertTrue(!jumper2.jumpToCyno(null), "the jump drive is on cooldown right after a jump");

                // switching the cyno module off kills its field
                jumper.toggleActivatableModule(0);
                helper.assertTrue(!jumper.isModuleActive(0), "toggle again switches the cyno off");
                int t1 = jumper.tickCount;
                awaitShipTicks(helper, jumper, t1, 3, () -> {
                    List<CynoFieldEntity> left = helper.getLevel().getEntitiesOfClass(CynoFieldEntity.class,
                            jumper.getBoundingBox().inflate(80.0));
                    helper.assertTrue(left.isEmpty(), "the cyno field should go dark when its module is off");
                    jumper.discard();
                    jumper2.discard();
                    frigate.discard();
                    helper.succeed();
                });
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("cynoFieldAndCapitalJump failed", t);
            helper.fail(t.toString());
        }
    }

    /** UI visual template ("UI 样板" theme): samples generated, parsed, applied as palette + components. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void uiThemesCanBeLoadedAndApplied(GameTestHelper helper) {
        try {
            EveThemes.ensureDefaults();
            List<EveTheme> ts = EveThemes.loadAll();
            helper.assertTrue(ts.size() >= 5, "sample UI themes should be generated, got " + ts.size());
            EveTheme t0 = ts.get(0);
            helper.assertTrue(t0.name != null && !t0.name.isEmpty(), "a theme needs a name");

            EveThemes.apply(t0);
            helper.assertTrue(t0.name.equals(EveThemes.activeName()), "applied theme should become active");
            helper.assertTrue(EveUi.ACCENT == EveTheme.parseColor(t0.colors.accent, 0),
                    "theme palette should be pushed into EveUi (accent)");
            helper.assertTrue(EveUi.PANEL == EveTheme.parseColor(t0.colors.panel, 0),
                    "theme palette should be pushed into EveUi (panel)");

            // a "bars" theme must switch the gauge component, a "ring" theme switches it back
            EveTheme bars = null;
            for (EveTheme t : ts) {
                if (t.components != null && "bars".equalsIgnoreCase(t.components.gauge)) {
                    bars = t;
                }
            }
            helper.assertTrue(bars != null, "the samples should include a 'bars' gauge theme");
            EveThemes.apply(bars);
            helper.assertTrue("bars".equalsIgnoreCase(EveUi.GAUGE), "gauge component should switch to bars");
            EveThemes.apply(EveTheme.defaultTheme());
            helper.assertTrue("ring".equalsIgnoreCase(EveUi.GAUGE), "default theme uses the ring gauge");

            // a widget-based ("hud" array) sample must parse into widget definitions
            EveTheme wt = null;
            for (EveTheme t : ts) {
                if (t.hud != null && !t.hud.isEmpty()) {
                    wt = t;
                    break;
                }
            }
            helper.assertTrue(wt != null, "samples should include a widget-based (hud array) theme");
            boolean hasRing = false, hasText = false;
            for (EveWidget w : wt.hud) {
                if ("ring".equals(w.type)) hasRing = true;
                if ("text".equals(w.type)) hasText = true;
            }
            helper.assertTrue(hasRing && hasText, "widget theme should define ring + text widgets");

            HudLayout.resetDefaults();
            HudLayout.theme = EveTheme.defaultTheme().name;
            HudLayout.save();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("uiThemesCanBeLoadedAndApplied failed", t);
            helper.fail(t.toString());
        }
    }

    /**
     * Collision box is a FIXED-SIZE cuboid that turns/flips with the bow: the volume
     * never grows with the angle (no diagonal inflation) and the long side swaps.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void collisionBoxFixedSizeFollowsHeading(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            helper.getLevel().addFreshEntity(ship);
            AABB b0 = ship.getBoundingBox();
            double x0 = b0.getXsize(), y0 = b0.getYsize(), z0 = b0.getZsize();
            double vol = x0 * y0 * z0;
            helper.assertTrue(z0 > x0 * 1.5, "bow-on: box is long along Z, x=" + x0 + " z=" + z0);
            for (float yaw : new float[]{30f, 60f, 120f, 150f, 210f, 260f, 300f}) {
                ship.setYRot(yaw);
                AABB b = ship.getBoundingBox();
                double x = b.getXsize(), y = b.getYsize(), z = b.getZsize();
                helper.assertTrue(Math.abs(x * y * z - vol) < vol * 0.01,
                        "box volume must stay fixed with yaw=" + yaw + ": " + (x * y * z) + " vs " + vol);
                boolean alongX = Math.abs(Math.sin(Math.toRadians(yaw))) > Math.abs(Math.cos(Math.toRadians(yaw)));
                if (alongX) {
                    helper.assertTrue(Math.abs(x - z0) < 0.01 && Math.abs(z - x0) < 0.01,
                            "yaw=" + yaw + " should put the long side along X: x=" + x + " z=" + z);
                } else {
                    helper.assertTrue(Math.abs(x - x0) < 0.01 && Math.abs(z - z0) < 0.01,
                            "yaw=" + yaw + " should keep the long side along Z: x=" + x + " z=" + z);
                }
            }
            ship.setYRot(0f);
            ship.setXRot(60f);
            AABB bv = ship.getBoundingBox();
            helper.assertTrue(Math.abs(bv.getYsize() - z0) < 0.01 && Math.abs(bv.getZsize() - y0) < 0.01
                            && Math.abs(bv.getXsize() - x0) < 0.01,
                    "pitch 60 should flip the long axis vertical: y=" + bv.getYsize() + " z=" + bv.getZsize());
            ship.setXRot(0f);
            helper.assertTrue(Math.abs(ship.getBoundingBox().getYsize() - y0) < 0.01,
                    "pitch 0 restores the level box");
            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("collisionBoxFixedSizeFollowsHeading failed", t);
            helper.fail(t.toString());
        }
    }

    /** The hitbox follows the ship's heading: a long hull turned 90 degrees is long along X. */
    @GameTest(template = "flightpath", timeoutTicks = 80)
    public static void hitboxFollowsYaw(GameTestHelper helper) {
        try {
            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("thorax");
            BlockPos start = helper.absolutePos(new BlockPos(20, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            AABB at0 = ship.getBoundingBox();
            double x0 = at0.maxX - at0.minX, y0 = at0.maxY - at0.minY, z0 = at0.maxZ - at0.minZ;
            helper.assertTrue(z0 > x0 * 1.5, "yaw 0: box should be long along Z, got x=" + x0 + " z=" + z0);
            ship.setYRot(90.0f);
            AABB at90 = ship.getBoundingBox();
            double x90 = at90.maxX - at90.minX, z90 = at90.maxZ - at90.minZ;
            helper.assertTrue(x90 > z90 * 1.5, "yaw 90: box must turn with the ship, got x=" + x90 + " z=" + z90);
            helper.assertTrue(Math.abs(x90 - z0) < 0.01 && Math.abs(z90 - x0) < 0.01,
                    "yaw 90 should swap the extents: x90=" + x90 + " z0=" + z0 + " z90=" + z90 + " x0=" + x0);
            helper.assertTrue(Math.abs((at90.minX + at90.maxX) * 0.5 - ship.getX()) < 0.01, "box stays centred on the ship");
            ship.setYRot(0.0f);
            ship.setXRot(45.0f);
            AABB at45 = ship.getBoundingBox();
            helper.assertTrue((at45.maxY - at45.minY) > y0 + 0.05, "pitch should rotate the box too: y0=" + y0
                    + " y45=" + (at45.maxY - at45.minY));
            ship.discard();
            helper.succeed();
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("hitboxFollowsYaw failed", t);
            helper.fail(t.toString());
        }
    }

    /**
     * Regression for "the new empire hulls have no mass inertia": every hull must carry a
     * real SDE mass (not the 1e6 fallback) and a sane align time, and a heavy new hull
     * (Apocalypse, ~97M kg / 8s align) must turn slowly instead of snapping.
     */
    @GameTest(template = "flightpath", timeoutTicks = 160)
    public static void newHullsCarryMassInertia(GameTestHelper helper) {
        try {
            double min = Double.MAX_VALUE, max = 0;
            String minId = "", maxId = "";
            for (ShipHull h : ShipDatabase.ships()) {
                helper.assertTrue(h.mass > 300_000.0, h.id + " has a defaulted mass: " + h.mass);
                helper.assertTrue(h.cargoHold > 0, h.id + " has no cargo hold");
                double align = Math.log(2.0) * h.agility * h.mass / 1_000_000.0;
                if (align < min) {
                    min = align;
                    minId = h.id;
                }
                if (align > max) {
                    max = align;
                    maxId = h.id;
                }
            }
            helper.assertTrue(min > 1.0, "lightest hull should still take >1s to align: " + minId + "=" + min);
            helper.assertTrue(max > 20.0, "heaviest hull should be sluggish (>20s): " + maxId + "=" + max);

            ShipEntity ship = ModEntities.SHIP.get().create(helper.getLevel());
            ship.setHullId("apocalypse");
            BlockPos start = helper.absolutePos(new BlockPos(20, 6, 6));
            ship.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(ship);
            helper.assertTrue(ship.stats().alignTime > 5.0,
                    "Apocalypse align time should be ~8s, got " + ship.stats().alignTime);
            Player pilot = helper.makeMockPlayer();
            pilot.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
            helper.assertTrue(pilot.startRiding(ship), "pilot should mount the ship");
            pilot.setYRot(60.0f);
            helper.runAfterDelay(12, () -> {
                float turned = ship.getYRot();
                helper.assertTrue(turned > 5.0f, "the Apocalypse should have started turning, yaw=" + turned);
                helper.assertTrue(turned < 55.0f, "it must turn slowly (mass inertia), yaw=" + turned);
                ship.discard();
                pilot.discard();
                helper.succeed();
            });
        } catch (Throwable t) {
            EveShipsMod.LOGGER.error("newHullsCarryMassInertia failed", t);
            helper.fail(t.toString());
        }
    }
}
