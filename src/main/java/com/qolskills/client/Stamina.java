package com.qolskills.client;

import com.qolskills.Net;
import com.qolskills.skills.SkillData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Stamina: barrita amarilla delgada encima de la de experiencia.
 * - Correr la gasta poco a poco; sin correr se rellena (más rápido quieto que caminando).
 * - Si llega a 0: cansado, no se puede correr y la barra se ve amarillo apagado. Al pasar el 40 % se puede volver a
 *   correr, pero sigue gastándose al ritmo normal (si la usas enseguida te vuelves a cansar).
 * - Si la dejas llenarse del todo parpadea en blanco una vez y vuelve a estar descansada: se gasta un poco más lento.
 * - Walljump (I-III), tecla de agarre (Espacio por defecto): en el aire, tocando una pared y manteniéndola te quedas
 *   agarrado 1,5 s (más con cada tier) y luego te vas deslizando despacio. Agarrado: W = trepar, S = deslizarte.
 *   Soltarla y volver a pulsarla rápido = walljump (a otra pared, o mantenla al tocar la misma para volver a
 *   agarrarte). Gasta poco a poco mientras estás agarrado, cada salto cuesta, y cuando se va acabando resbalas más.
 * - En el aire (saltando o cayendo) la stamina se queda igual; planeando con élitras se recarga (no se puede hacer dash).
 * - Dash (I-IV): impulso con su tecla; cuesta stamina y tiene tiempo de espera. El IV te hace inmune durante el impulso.
 * - Cuando se está agotando (menos del 25 % y bajando) la barra parpadea.
 */
public final class Stamina {
    private enum State { RESTED, EXHAUSTED, TIRED }

    private static final float DRAIN = 1f / 300f;          // 15 s corriendo de llena a vacía
    private static final float RESTED_DRAIN = 0.8f;        // descansada: un poco más lento
    private static final float REGEN_MOVE = 1f / 500f;     // caminando: 25 s para llenarse
    private static final float REGEN_IDLE = 1f / 200f;     // quieto: 10 s
    private static final float CLING_DRAIN = 1f / 170f;    // agarrado quieto: ~8,5 s (Walljump I)
    private static final float CLIMB_MUL = 1.35f;          // trepando gasta algo más
    private static final float SLIDE_MUL = 0.55f;          // deslizándote o resbalando gasta algo menos
    private static final float REGRAB_COST = 0.035f;       // volver a agarrarte cuesta un pellizco
    /** Duración del impulso del dash (y de la inmunidad del Dash IV). */
    public static final int DASH_TIME = 8;

    /** Duración según el tier (el IV es más largo: más tiempo inmune). */
    public static int dashTime(int tier) { return tier >= 4 ? com.qolskills.skills.SkillEvents.DASH_TIME_IV : DASH_TIME; }

    private static int dashBoost;
    private static double boostX, boostZ, boostSp;
    private static final float JUMP_COST = 0.11f;
    private static final float HOP_COST = 0.035f;          // saltar normal (desde el suelo)
    private static boolean hopped;

    /** El jugador local saltó desde el suelo (LivingJumpEvent). */
    public static void jumped() { hopped = true; }
    private static final float UNLOCK = 0.4f;
    private static float value = 1f, prev = 1f;
    private static State state = State.RESTED;
    private static int flash, cooldown, gripTicks, tick;
    private static boolean clinging, jumpWasDown, grabWasDown;
    private static Direction wall, lastWall;
    private static int released = 99;   // ticks desde que soltaste la pared
    private static final int HOLD = 30, RETAP = 7;

    private Stamina() {}

    public static void reset() { value = prev = 1f; state = State.RESTED; flash = 0; clinging = false; }

    /** Sin stamina no se puede empezar a correr (lo usa el mixin de LocalPlayer). */
    public static boolean blocked() { return state == State.EXHAUSTED; }

    private static boolean exempt(LocalPlayer p) { return p == null || p.isCreative() || p.isSpectator(); }

    private static int line(LocalPlayer p, String prefix) { return SkillData.get(p).line(prefix); }

    // ---- dash
    private static int dashCd, dashMax = 1;

    /** 0 = recién usado, 1 = listo. */
    public static float dashProgress() { return dashCd <= 0 ? 1f : 1f - dashCd / (float) dashMax; }

    public static int dashTier() {
        var p = Minecraft.getInstance().player;
        return p == null ? 0 : line(p, "DASH");
    }

    public static boolean dashUnlocked() {
        var p = Minecraft.getInstance().player;
        return p != null && line(p, "DASH") > 0;
    }

    /** Pared que toca el jugador (cualquier lado), o null. */
    private static Direction wallTouch(LocalPlayer p) {
        for (Direction d : Direction.Plane.HORIZONTAL)
            if (!p.level().noCollision(p, p.getBoundingBox().move(d.getStepX() * 0.08, 0, d.getStepZ() * 0.08))) return d;
        return null;
    }

    static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        prev = value;
        tick++;
        if (flash > 0) flash--;
        if (dashCd > 0) dashCd--;
        if (exempt(p)) {
            value = 1f; state = State.RESTED; clinging = false;
            while (SkillsClient.DASH.consumeClick()) {}
            return;
        }
        if (mc.isPaused()) return;
        if (cooldown > 0) cooldown--;
        boolean jumpDown = mc.options.keyJump.isDown(), jumpPressed = jumpDown && !jumpWasDown;
        jumpWasDown = jumpDown;
        boolean grabDown = SkillsClient.GRAB.isDown(), grabPressed = grabDown && !grabWasDown;
        grabWasDown = grabDown;
        if (released < 99) released++;
        int wallT = line(p, "WALL"), stamT = line(p, "STAM"), dashT = line(p, "DASH");
        // oxígeno: con menos aire todo cuesta más y se recupera más lento (sin aire no se recupera)
        float oxy = com.qolskills.skills.Altitude.oxygen(p), costMul = 1f + 0.6f * (1f - oxy);
        float climbMul = (1f - 0.25f * Math.max(0, wallT - 1)) * costMul;   // Walljump I-III: 100 %, 75 %, 50 % del gasto

        // ---- dash (tecla propia): impulso hacia donde te mueves (o hacia donde miras)
        while (SkillsClient.DASH.consumeClick()) {
            if (dashT <= 0 || dashCd > 0 || com.qolskills.revive.Revive.clientDowned || state == State.EXHAUSTED || value < 0.2f || p.isPassenger() || p.isFallFlying() || mc.screen != null) continue;
            float f = p.input.forwardImpulse, s = p.input.leftImpulse;
            if (f == 0 && s == 0) f = 1;
            double yaw = Math.toRadians(p.getYRot()), il = Math.hypot(f, s);
            double ix = (s * Math.cos(yaw) - f * Math.sin(yaw)) / il, iz = (f * Math.cos(yaw) + s * Math.sin(yaw)) / il;
            int dt = Math.min(3, dashT);
            double sp = dashT >= 4 ? 1.3 : 0.85 + 0.12 * dt;
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(ix * sp, Math.max(v.y, p.onGround() ? 0.12 : 0.05), iz * sp);
            value -= 0.2f * costMul;
            com.qolskills.skills.Altitude.markDash(p);
            dashMax = dashCd = switch (dashT) { case 1 -> 60; case 2 -> 50; default -> 40; };   // 3 s, 2,5 s, 2 s, 2 s
            if (dashT >= 4) { dashBoost = 5; boostX = ix; boostZ = iz; boostSp = sp * 0.8; }   // el IV mantiene el impulso un poco más
            PacketDistributor.sendToServer(Net.Dash.INSTANCE);
            DashFx.start(p, dashT, (float) ix, (float) iz);
        }

        if (dashBoost > 0) {
            dashBoost--;
            Vec3 v = p.getDeltaMovement();
            if (v.horizontalDistance() < boostSp) p.setDeltaMovement(boostX * boostSp, v.y, boostZ * boostSp);
        }

        // ---- pared (mantener la tecla de agarre)
        boolean air = !p.onGround() && !p.isInWater() && !p.isInLava() && !p.isPassenger() && !p.getAbilities().flying
                && !p.onClimbable() && !p.isFallFlying();
        boolean can = wallT > 0 && air && !com.qolskills.revive.Revive.clientDowned && state != State.EXHAUSTED && mc.screen == null;
        Direction touch = can ? wallTouch(p) : null;
        Direction w = can && cooldown == 0 && grabDown ? touch : null;
        // walljump: volver a pulsar la tecla de agarre justo después de soltar (o saltar estando agarrado)
        Direction from = clinging ? wall : released <= RETAP ? (touch != null ? touch : lastWall) : null;
        boolean jumpKey = (grabPressed && !clinging && released <= RETAP) || (clinging && jumpPressed && !SkillsClient.GRAB.same(mc.options.keyJump));
        if (can && from != null && jumpKey && value >= JUMP_COST * climbMul * 0.5f) {
            // hacia fuera de la pared y arriba
            Vec3 v = p.getDeltaMovement();
            double push = 0.42 + 0.05 * Math.max(0, wallT - 1), up = 0.58 + 0.05 * Math.max(0, wallT - 1);   // más fuerte con cada tier
            p.setDeltaMovement(-from.getStepX() * push + v.x * 0.2, up, -from.getStepZ() * push + v.z * 0.2);
            released = 99;
            value -= JUMP_COST * climbMul;
            cooldown = 7;
            clinging = false;
            w = null;
            PacketDistributor.sendToServer(Net.Grip.INSTANCE);
            p.playSound(net.minecraft.sounds.SoundEvents.WOOL_STEP, 0.6f, 1.4f);
        }
        boolean was = clinging;
        clinging = w != null && p.getDeltaMovement().y < 0.15;
        if (was && !clinging) { released = 0; lastWall = wall; }
        if (clinging) {
            wall = w;
            if (!was) { value -= REGRAB_COST * climbMul; gripTicks = 0; }   // agarrarse otra vez baja algo de golpe
            // 1 s quieto; luego te deslizas despacio. Con poca stamina resbalas más (menos con más tier).
            // Agachado te deslizas hacia abajo a propósito.
            // W = trepar (más rápido con cada tier), S o agacharse = deslizarte hacia abajo a propósito.
            float fwd = p.input.forwardImpulse;
            int hold = HOLD + 10 * Math.max(0, wallT - 1);
            float slip = (1f - Math.min(1f, Math.max(0f, value) / 0.3f)) * (0.2f - 0.06f * (wallT - 1));
            if (gripTicks >= hold) slip = Math.max(slip, Math.min(0.08f, 0.015f + (gripTicks - hold) * 0.003f));
            if (fwd < 0 || p.isShiftKeyDown()) slip = Math.max(slip, 0.18f);
            boolean climb = fwd > 0 && !p.isShiftKeyDown() && value > 0.08f;
            boolean sliding = !climb && slip > 0.06f;
            value -= CLING_DRAIN * climbMul * (climb ? CLIMB_MUL : sliding ? SLIDE_MUL : 1f);
            Vec3 v = p.getDeltaMovement();
            if (climb) {
                p.setDeltaMovement(v.x * 0.6, 0.1 + 0.025 * Math.max(0, wallT - 1), v.z * 0.6);
                gripTicks = Math.min(gripTicks, hold - 1);   // trepar no gasta el tiempo de agarre
            } else if (v.y < -slip) p.setDeltaMovement(v.x * 0.6, -slip, v.z * 0.6);
            else if (gripTicks < hold && !sliding && v.y > 0) p.setDeltaMovement(v.x * 0.6, 0, v.z * 0.6);   // al dejar de trepar, quieto
            p.resetFallDistance();
            if (++gripTicks % 5 == 0) PacketDistributor.sendToServer(Net.Grip.INSTANCE);
        }

        if (hopped) {   // saltar también gasta
            hopped = false;
            if (!clinging) value -= HOP_COST * costMul;
        }

        // ---- correr / recuperar
        boolean sprint = p.isSprinting() && !p.isPassenger() && !p.getAbilities().flying;
        double mv = p.getDeltaMovement().horizontalDistanceSqr();
        boolean moving = mv > 1.0E-4 || p.input.hasForwardImpulse() || p.input.leftImpulse != 0;
        // en el aire (saltando o cayendo) se queda igual; planeando con élitras descansas
        boolean elytra = p.isFallFlying();
        boolean airborne = !p.onGround() && !elytra && !p.isInWater() && !p.isInLava() && !p.onClimbable()
                && !p.isPassenger() && !p.getAbilities().flying;
        if (clinging || airborne) {
            // nada: la pared ya gastó arriba
        } else if (sprint) {
            float mul = 1f - 0.08f * stamT;
            value -= DRAIN * mul * costMul * (state == State.RESTED ? RESTED_DRAIN : 1f);
        } else if (cooldown == 0) {
            float mul = (1f + 0.15f * stamT) * oxy;
            value += (moving && !elytra ? REGEN_MOVE : REGEN_IDLE) * mul;
        }
        if (value <= 0f) { value = 0f; state = State.EXHAUSTED; clinging = false; }
        if (state == State.EXHAUSTED && value >= UNLOCK) state = State.TIRED;
        if (value >= 1f) {
            value = 1f;
            if (state != State.RESTED) { state = State.RESTED; flash = 8; }   // se recuperó del todo: parpadeo blanco
        }
        if (blocked() && p.isSprinting()) p.setSprinting(false);
    }

    /** Capa propia (solo si la HUD de QoL & Skills está desactivada). */
    static void render(GuiGraphics g, DeltaTracker dt) {
        if (HudConfig.enabled()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || p.isPassenger()) return;
        drawBar(g, g.guiWidth() / 2 - 91, g.guiHeight() - 32, 182, dt.getGameTimeDeltaPartialTick(false));
    }

    /**
     * Barra de 5 px con marco: amarillo vivo (descansada) / apagado (cansada), brillo arriba, muescas cada 10 %,
     * marca del 40 % cuando estás agotado, destello blanco al llenarse y parpadeo cuando se está acabando.
     */
    static void drawBar(GuiGraphics g, int x, int y, int w, float pt) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (exempt(p)) return;
        float v = Math.max(0f, Math.min(1f, prev + (value - prev) * pt));
        int h = 2, fill = Math.round(w * v);   // línea delgada sobre la experiencia
        boolean low = value < 0.25f && value < prev && state != State.EXHAUSTED;
        int col = flash > 0 && (flash / 2) % 2 == 0 ? 0xFFFFFFFF
                : low && (tick / 3) % 2 == 0 ? 0xFF7A6E40
                : state == State.RESTED ? HudConfig.color(HudConfig.Element.STAMINA)
                : state == State.TIRED ? Bars.mix(HudConfig.color(HudConfig.Element.STAMINA), 0xFF000000, 0.12f)
                : Bars.mix(HudConfig.color(HudConfig.Element.STAMINA), 0xFF000000, 0.35f);
        g.fill(x, y, x + w, y + h, 0xA0000000);
        if (fill > 0) {
            g.fill(x, y, x + fill, y + h, col);
            g.fill(x, y, x + fill, y + 1, brighter(col));
        }
        if (state == State.EXHAUSTED) {   // a partir de aquí puedes volver a correr
            int mx = x + Math.round(w * UNLOCK);
            g.fill(mx, y, mx + 1, y + h, 0xFFFFFFFF);
        }
    }

    private static int brighter(int c) {
        int r = Math.min(255, ((c >> 16) & 255) + 30), gg = Math.min(255, ((c >> 8) & 255) + 30), b = Math.min(255, (c & 255) + 30);
        return 0xFF000000 | (r << 16) | (gg << 8) | b;
    }
}
