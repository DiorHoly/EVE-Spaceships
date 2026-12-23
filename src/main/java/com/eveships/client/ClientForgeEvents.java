package com.eveships.client;

import com.eveships.EveShipsMod;
import com.eveships.client.screen.CynoListScreen;
import com.eveships.client.screen.HudLayoutScreen;
import com.eveships.client.ui.EveHud;
import com.eveships.client.screen.WaypointScreen;
import com.eveships.core.FittingStats;
import com.eveships.core.ModuleDef;
import com.eveships.entity.ShipEntity;
import com.eveships.init.ModItems;
import com.eveships.network.C2SActivateModulePacket;
import com.eveships.network.C2SDronePacket;
import com.eveships.network.C2SFireControlPacket;
import com.eveships.network.C2SFirePacket;
import com.eveships.network.C2SFlightAuxPacket;
import com.eveships.network.C2SOpenFittingPacket;
import com.eveships.network.C2SWaypointPacket;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Client-side ship controls: fire key, fire control, camera, HUD and waypoint markers. */
@Mod.EventBusSubscriber(modid = EveShipsMod.MODID, value = Dist.CLIENT)
public class ClientForgeEvents {
    private static boolean lastFireDown;
    private static boolean lastDescendDown;
    private static boolean freeLookActive;
    private static boolean lastFreeLookSent;
    private static boolean wasRiding;

    /** True for the key mappings this mod uses for piloting (they keep working while flying). */
    private static boolean isShipKey(KeyMapping km) {
        if (km == Minecraft.getInstance().options.keyTogglePerspective) {
            return true; // F5 camera cycle stays available while piloting
        }
        if ("key.categories.eveships".equals(km.getCategory())) {
            return true; // every key of this mod belongs to the ship controls (never swallow)
        }
        if (km == ClientSetup.FIRE_KEY || km == ClientSetup.MODE_KEY || km == ClientSetup.LOCK_KEY
                || km == ClientSetup.WP_ADD_KEY || km == ClientSetup.WP_CLEAR_KEY
                || km == ClientSetup.AUTOPILOT_KEY || km == ClientSetup.CAMERA_KEY
                || km == ClientSetup.WARP_KEY || km == ClientSetup.FREELOOK_KEY
                || km == ClientSetup.WAYPOINT_LIST_KEY || km == ClientSetup.DRONE_KEY
                || km == ClientSetup.JUMP_KEY) {
            return true;
        }
        for (KeyMapping m : ClientSetup.MODULE_KEYS) {
            if (m == km) {
                return true;
            }
        }
        return false;
    }

    /**
     * While piloting, all vanilla interaction (hotbar slots, drop, swap, attack,
     * use, scroll) is disabled and every other key binding (vanilla or modded)
     * is swallowed - only the ship controls fire. Pressing E opens the ship
     * fitting screen instead of the vanilla inventory.
     *
     * Runs at the START of the client tick, before Minecraft.handleKeybinds().
     */
    @SubscribeEvent
    public static void onClientTickStart(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null
                || !(mc.player.getVehicle() instanceof ShipEntity)) {
            return;
        }
        while (mc.options.keyInventory.consumeClick()) {
            C2SOpenFittingPacket.send();
        }
        for (KeyMapping km : mc.options.keyMappings) {
            if (isShipKey(km)) {
                continue;
            }
            while (km.consumeClick()) {
                // swallowed: the ship controls take priority over every other binding
            }
        }
    }

    /** Left/right click interactions (attack, use item, pick block) are disabled while piloting. */
    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof ShipEntity) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** Mouse wheel must not cycle the hotbar while piloting. */
    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && mc.player != null && mc.player.getVehicle() instanceof ShipEntity) {
            event.setCanceled(true);
        }
    }

    /** The vanilla hotbar is hidden while piloting (the ship HUD replaces it). */
    @SubscribeEvent
    public static void onRenderGuiPre(RenderGuiOverlayEvent.Pre event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof ShipEntity) {
            event.setCanceled(true);
        }
    }

    /** No first-person hand / held item while piloting. */
    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof ShipEntity) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean riding = mc.player != null && mc.player.getVehicle() instanceof ShipEntity;
        if (riding && !wasRiding) {
            // Boarding starts in the third-person view (the ship is the avatar).
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        if (!riding && wasRiding && !mc.options.getCameraType().isFirstPerson()) {
            // Leaving the ship returns to the normal first-person view.
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        wasRiding = riding;

        // fire key (manual mode)
        boolean down = ClientSetup.FIRE_KEY.isDown() && riding;
        if (down != lastFireDown) {
            lastFireDown = down;
            C2SFirePacket.send(down);
        }
        // flight aux state: descend (sprint/Ctrl) + third-person free-look mode
        boolean descendDown = riding && mc.options.keySprint.isDown();
        boolean thirdPerson = riding && !mc.options.getCameraType().isFirstPerson();
        if (!thirdPerson && freeLookActive) {
            freeLookActive = false; // free look only exists in the third-person view
        }
        if (freeLookActive != lastFreeLookSent || descendDown != lastDescendDown) {
            lastDescendDown = descendDown;
            lastFreeLookSent = freeLookActive;
            C2SFlightAuxPacket.send(descendDown, freeLookActive);
        }

        if (riding) {
            while (ClientSetup.MODE_KEY.consumeClick()) {
                C2SFireControlPacket.cycleMode();
            }
            while (ClientSetup.LOCK_KEY.consumeClick()) {
                // Third person: the vanilla hitResult ray starts at the player's eye (inside the
                // ship) and hits our own hull first - so lock with a ray from the real camera.
                Entity aimed = findAimTarget(mc);
                int id = aimed == null ? -1 : aimed.getId();
                if (id >= 0 && mc.player.getVehicle() instanceof ShipEntity ship
                        && ship.clientLockedTargetId() == id) {
                    id = -1; // pressing V on the already locked target unlocks it
                }
                C2SFireControlPacket.lockTarget(id);
            }
            while (ClientSetup.WP_ADD_KEY.consumeClick()) {
                C2SWaypointPacket.add(waypointFromAim(mc));
            }
            while (ClientSetup.WP_CLEAR_KEY.consumeClick()) {
                C2SWaypointPacket.clear();
            }
            while (ClientSetup.AUTOPILOT_KEY.consumeClick()) {
                C2SWaypointPacket.toggle();
            }
            while (ClientSetup.CAMERA_KEY.consumeClick()) {
                // C cycles exactly like vanilla F5: first person -> third back -> third front.
                mc.options.setCameraType(mc.options.getCameraType().cycle());
            }
            while (ClientSetup.FREELOOK_KEY.consumeClick()) {
                // X toggles the third-person free-look mode (mouse looks around, heading stays)
                if (!mc.options.getCameraType().isFirstPerson()) {
                    freeLookActive = !freeLookActive;
                }
            }
            while (ClientSetup.WARP_KEY.consumeClick()) {
                C2SWaypointPacket.warp();
            }
            while (ClientSetup.HUD_LAYOUT_KEY.consumeClick()) {
                if (mc.screen == null) {
                    mc.setScreen(new HudLayoutScreen()); // H: drag / scale the HUD elements
                }
            }
            while (ClientSetup.JUMP_KEY.consumeClick()) {
                if (mc.screen != null) {
                    continue; // a screen is already open: only consume the click
                }
                // J: open the list of acceptable cynosural beacons, jump to the chosen one
                if (mc.player != null && mc.player.getVehicle() instanceof ShipEntity ship) {
                    if (ship.hasJumpDrive()) {
                        mc.setScreen(new CynoListScreen(ship));
                    } else {
                        mc.player.displayClientMessage(
                                Component.translatable("msg.eveships.jump_no_drive"), true);
                    }
                }
            }
            while (ClientSetup.WAYPOINT_LIST_KEY.consumeClick()) {
                // L opens the waypoint list: pick the current waypoint, delete entries, clear all
                if (mc.screen == null && mc.player.getVehicle() instanceof ShipEntity ship) {
                    mc.setScreen(new WaypointScreen(ship));
                }
            }
            while (ClientSetup.DRONE_KEY.consumeClick()) {
                C2SDronePacket.send(); // U: launch all drone / fighter bays, or recall the wings
            }
            for (int i = 0; i < ClientSetup.MODULE_KEYS.length; i++) {
                while (ClientSetup.MODULE_KEYS[i].consumeClick()) {
                    C2SActivateModulePacket.send(i);
                }
            }
        }
    }

    private static BlockPos waypointFromAim(Minecraft mc) {
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult bhr) {
            return bhr.getBlockPos().above(2);
        }
        Vec3 look = mc.player.getViewVector(1.0f).scale(30.0 * EveShipsMod.distanceScale());
        Vec3 pos = mc.player.position().add(look);
        return new BlockPos((int) Math.floor(pos.x), Math.max(-64, (int) Math.floor(pos.y + 0.5)),
                (int) Math.floor(pos.z));
    }

    /**
     * The entity under the crosshair, ray-cast from the real camera position along the
     * camera's view direction. Works in the third-person orbit view too (the vanilla
     * {@code mc.hitResult} ray starts at the player's eye, i.e. inside our own ship).
     * Returns null when nothing is aimed at.
     */
    private static Entity findAimTarget(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 from = cam.getPosition();
        Vec3 dir = Vec3.directionFromRotation(cam.getXRot(), cam.getYRot());
        double range = 180.0 * EveShipsMod.distanceScale();
        Vec3 to = from.add(dir.scale(range));
        Entity ownVehicle = mc.player.getVehicle();
        Entity best = null;
        double bestDist = range * range;
        AABB area = new AABB(from, to).inflate(1.0);
        for (Entity e : mc.level.getEntities(mc.player, area, e -> e != mc.player
                && e != ownVehicle && e.isPickable() && e.isAlive()
                && !(e.getVehicle() instanceof ShipEntity)
                && !(e instanceof Player p && p.isSpectator()))) {
            java.util.Optional<Vec3> hit = e.getBoundingBox().inflate(0.25).clip(from, to);
            if (hit.isPresent()) {
                double d = hit.get().distanceToSqr(from);
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                }
            }
        }
        return best;
    }

    // ---- camera: first / third person piloting --------------------------

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof ShipEntity ship)) {
            return;
        }
        // Chase camera whenever the camera type is not first person (C or F5 both cycle it).
        boolean chase = !mc.options.getCameraType().isFirstPerson();
        if (!chase) {
            return;
        }
        // Orbit camera anchored at the ship and steered by the pilot's own look
        // (mouse). Only the camera POSITION is moved here - the view angles stay
        // the player's own, so the mouse can freely rotate and tilt the view at
        // any time instead of being locked to a fixed angle.
        // Anchor at the ship's INTERPOLATED position (same value the hull is rendered at),
        // otherwise the camera would hold the raw tick position while the hull is lerped.
        Vec3 center = ship.getPosition((float) event.getPartialTick()); // model centre (centred box)
        // orbit just outside the ship's largest dimension (EVE-radius based sizes / 2) so the
        // hull fills the view and still fits inside the 320-block ship render distance.
        double span = Math.max(ship.hull().boxLength,
                Math.max(ship.hull().boxWidth, ship.hull().boxHeight));
        double dist = 8.0 + span * 0.86;
        float pitch = Mth.clamp(mc.player.getXRot(), -80.0f, 90.0f);
        Vec3 look = Vec3.directionFromRotation(pitch, mc.player.getYRot());
        Vec3 camPos = center.subtract(look.scale(dist));
        // pull the camera in when terrain blocks the line of sight (like vanilla 3rd person)
        if (mc.level != null) {
            BlockHitResult hit = mc.level.clip(new ClipContext(center, camPos,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 dir = camPos.subtract(center).normalize();
                camPos = hit.getLocation().subtract(dir.scale(0.35));
            }
        }
        event.getCamera().setPosition(camPos);
    }

    /** While piloting a ship the player model must not be drawn - the ship is the avatar. */
    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (event.getEntity().getVehicle() instanceof ShipEntity) {
            event.setCanceled(true);
        }
    }

    // ---- HUD ------------------------------------------------------------

    @SubscribeEvent
    public static void onRenderGui(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_HEALTH.id())) {
            return; // the event fires per overlay element; draw only once
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        if (mc.screen instanceof HudLayoutScreen) {
            return; // the layout editor draws its own HUD preview + outline boxes
        }
        if (!(mc.player.getVehicle() instanceof ShipEntity ship)) {
            return;
        }
        FittingStats s = ship.stats();
        if (s == null) {
            return;
        }
        EveHud.render(event.getGuiGraphics(), mc, ship, s);
    }

    // ---- waypoint markers in the world ---------------------------------

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof ShipEntity ship)) {
            return;
        }
        List<BlockPos> waypoints = ship.waypoints();
        Entity locked = mc.level == null ? null : mc.level.getEntity(ship.clientLockedTargetId());
        if (locked != null && locked.isRemoved()) {
            locked = null;
        }
        if (waypoints.isEmpty() && locked == null) {
            return;
        }
        PoseStack stack = event.getPoseStack();
        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        int index = ship.waypointIndex();

        RenderSystem.disableDepthTest();
        for (int i = 0; i < waypoints.size(); i++) {
            BlockPos wp = waypoints.get(i);
            double px = wp.getX() + 0.5 - camPos.x;
            double py = wp.getY() - camPos.y;
            double pz = wp.getZ() + 0.5 - camPos.z;
            boolean current = i == index; // the manually selected waypoint is always highlighted
            float r = current ? 1.0f : 0.35f;
            float g = current ? 0.85f : 0.9f;
            float b = current ? 0.3f : 1.0f;
            float a = current ? 1.0f : 0.6f;
            stack.pushPose();
            stack.translate(px, py, pz);
            // vertical beam + horizontal cross
            vertex(lines, stack, 0, 0, 0, r, g, b, a);
            vertex(lines, stack, 0, 24, 0, r, g, b, a);
            vertex(lines, stack, -1.5f, 12, 0, r, g, b, a);
            vertex(lines, stack, 1.5f, 12, 0, r, g, b, a);
            vertex(lines, stack, 0, 12, -1.5f, r, g, b, a);
            vertex(lines, stack, 0, 12, 1.5f, r, g, b, a);
            vertex(lines, stack, -1.5f, 0, 0, r, g, b, a);
            vertex(lines, stack, 1.5f, 0, 0, r, g, b, a);
            vertex(lines, stack, 0, 0, -1.5f, r, g, b, a);
            vertex(lines, stack, 0, 0, 1.5f, r, g, b, a);
            stack.popPose();
        }
        if (locked != null) {
            drawTargetHighlight(lines, stack, locked, camPos,
                    (mc.level.getGameTime() % 100000L) + event.getPartialTick());
        }
        buffers.endBatch(RenderType.lines());
        RenderSystem.enableDepthTest();
    }

    /**
     * EVE style "locked target" bracket around the target: pulsing gold corner brackets,
     * a dim full box and a small pointer marker hovering above it.
     */
    private static void drawTargetHighlight(VertexConsumer lines, PoseStack stack, Entity target,
                                            Vec3 cam, float time) {
        AABB bb = target.getBoundingBox().inflate(0.2);
        double sx = Math.max(0.5, bb.maxX - bb.minX);
        double sy = Math.max(0.5, bb.maxY - bb.minY);
        double sz = Math.max(0.5, bb.maxZ - bb.minZ);
        double x0 = bb.minX - cam.x, y0 = bb.minY - cam.y, z0 = bb.minZ - cam.z;
        stack.pushPose();
        stack.translate(x0, y0, z0);
        float pulse = 0.6f + 0.4f * Mth.sin(time * 0.22f);
        float r = 1.0f, g = 0.80f, b = 0.32f;
        float a = 0.55f + 0.45f * pulse;

        // corner brackets: three short segments at each of the 8 corners
        double len = Math.max(0.35, Math.min(2.2, 0.28 * Math.min(sx, Math.min(sy, sz))));
        for (int cx = 0; cx < 2; cx++) {
            for (int cy = 0; cy < 2; cy++) {
                for (int cz = 0; cz < 2; cz++) {
                    double px = cx == 0 ? 0 : sx;
                    double py = cy == 0 ? 0 : sy;
                    double pz = cz == 0 ? 0 : sz;
                    double dx = cx == 0 ? len : -len;
                    double dy = cy == 0 ? len : -len;
                    double dz = cz == 0 ? len : -len;
                    vertex(lines, stack, (float) px, (float) py, (float) pz, r, g, b, a);
                    vertex(lines, stack, (float) (px + dx), (float) py, (float) pz, r, g, b, a);
                    vertex(lines, stack, (float) px, (float) py, (float) pz, r, g, b, a);
                    vertex(lines, stack, (float) px, (float) (py + dy), (float) pz, r, g, b, a);
                    vertex(lines, stack, (float) px, (float) py, (float) pz, r, g, b, a);
                    vertex(lines, stack, (float) px, (float) py, (float) (pz + dz), r, g, b, a);
                }
            }
        }
        // dim full box outline
        float a2 = 0.18f + 0.22f * pulse;
        for (int k = 0; k < 4; k++) {
            double yy = (k & 1) == 0 ? 0 : sy;
            double zz = (k & 2) == 0 ? 0 : sz;
            vertex(lines, stack, 0, (float) yy, (float) zz, r, g, b, a2);
            vertex(lines, stack, (float) sx, (float) yy, (float) zz, r, g, b, a2);
            double xx = (k & 1) == 0 ? 0 : sx;
            vertex(lines, stack, (float) xx, 0, (float) zz, r, g, b, a2);
            vertex(lines, stack, (float) xx, (float) sy, (float) zz, r, g, b, a2);
            vertex(lines, stack, (float) xx, (float) yy, 0, r, g, b, a2);
            vertex(lines, stack, (float) xx, (float) yy, (float) sz, r, g, b, a2);
        }
        // pointer marker ("V") hovering above the target
        double mx = sx * 0.5, mz = sz * 0.5;
        double my = sy + 1.4 + 0.35 * Mth.sin(time * 0.28f);
        vertex(lines, stack, (float) (mx - 0.8), (float) (my + 0.7), (float) mz, r, g, b, 0.95f);
        vertex(lines, stack, (float) mx, (float) my, (float) mz, r, g, b, 0.95f);
        vertex(lines, stack, (float) (mx + 0.8), (float) (my + 0.7), (float) mz, r, g, b, 0.95f);
        vertex(lines, stack, (float) mx, (float) my, (float) mz, r, g, b, 0.95f);
        stack.popPose();
    }

    private static void vertex(VertexConsumer v, PoseStack stack, float x, float y, float z,
                               float r, float g, float b, float a) {
        // RenderType.lines() uses POSITION_COLOR_NORMAL; the normal is mandatory.
        v.vertex(stack.last().pose(), x, y, z).color(r, g, b, a)
                .normal(stack.last().normal(), 0.0f, 1.0f, 0.0f).endVertex();
    }
}
