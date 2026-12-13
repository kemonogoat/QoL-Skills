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
 * - Walljump (I-III): en el aire, tocando una pared y manteniendo la tecla de agarre te quedas agarrado; gasta sin parar
 *   mientras estás agarrado, algo menos si te deslizas (agachado) o resbalas, y volver a agarrarte cuesta un poco de golpe.
 *   Cuando se va acabando empiezas a resbalar. Saltar agarrado = walljump.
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
    private static final float CLING_DRAIN = 1f / 90f;     // agarrado quieto: ~4,5 s
    private static final float SLIDE_MUL = 0.55f;          // deslizándote o resbalando gasta algo menos
    private static final float REGRAB_COST = 0.06f;        // volver a agarrarte cuesta un pellizco
    /** Duración del impulso del dash (y de la inmunidad del Dash IV). */
    public static final int DASH_TIME = 8;
    private static final float JUMP_COST = 0.18f;
    private static final float UNLOCK = 0.4f;
    private static float value = 1f, prev = 1f;
    private static State state = State.RESTED;
    private static int flash, cooldown, gripTicks, tick;
    private static boolean clinging, jumpWasDown;
    private static Direction wall;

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
        int wallT = line(p, "WALL"), stamT = line(p, "STAM"), dashT = line(p, "DASH");
        float climbMul = 1f - 0.18f * Math.max(0, wallT - 1);   // Walljump I-III

        // ---- dash (tecla propia): impulso hacia donde te mueves (o hacia donde miras)
        while (SkillsClient.DASH.consumeClick()) {
            if (dashT <= 0 || dashCd > 0 || state == State.EXHAUSTED || value < 0.2f || p.isPassenger() || p.isFallFlying() || mc.screen != null) continue;
            float f = p.input.forwardImpulse, s = p.input.leftImpulse;
            if (f == 0 && s == 0) f = 1;
            double yaw = Math.toRadians(p.getYRot()), il = Math.hypot(f, s);
            double ix = (s * Math.cos(yaw) - f * Math.sin(yaw)) / il, iz = (f * Math.cos(yaw) + s * Math.sin(yaw)) / il;
            int dt = Math.min(3, dashT);
            double sp = 0.85 + 0.12 * dt;
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(ix * sp, Math.max(v.y, p.onGround() ? 0.12 : 0.05), iz * sp);
            value -= 0.2f;
            dashMax = dashCd = dashT >= 4 ? 45 : 70 - 10 * (dt - 1);
            PacketDistributor.sendToServer(Net.Dash.INSTANCE);
            DashFx.start(p, dashT, (float) ix, (float) iz);
        }

        // ---- pared (mantener la tecla de agarre)
        boolean air = !p.onGround() && !p.isInWater() && !p.isInLava() && !p.isPassenger() && !p.getAbilities().flying
                && !p.onClimbable() && !p.isFallFlying();
        Direction w = wallT > 0 && air && cooldown == 0 && state != State.EXHAUSTED && mc.screen == null && SkillsClient.GRAB.isDown()
                ? wallTouch(p) : null;
        if (clinging && jumpPressed && wall != null && value >= JUMP_COST * climbMul * 0.5f) {
            // walljump: hacia fuera de la pared y arriba
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(-wall.getStepX() * 0.42 + v.x * 0.2, 0.58, -wall.getStepZ() * 0.42 + v.z * 0.2);
            value -= JUMP_COST * climbMul;
            cooldown = 7;
            clinging = false;
            w = null;
            PacketDistributor.sendToServer(Net.Grip.INSTANCE);
            p.playSound(net.minecraft.sounds.SoundEvents.WOOL_STEP, 0.6f, 1.4f);
        }
        boolean was = clinging;
        clinging = w != null && p.getDeltaMovement().y < 0.15;
        if (clinging) {
            wall = w;
            if (!was) value -= REGRAB_COST * climbMul;   // agarrarse otra vez baja algo de golpe
            // con stamina te quedas quieto; cuando se va acabando empiezas a resbalar (menos con más tier).
            // Agachado te deslizas hacia abajo a propósito.
            float slip = (1f - Math.min(1f, Math.max(0f, value) / 0.35f)) * (0.24f - 0.06f * (wallT - 1));
            if (p.isShiftKeyDown()) slip = Math.max(slip, 0.16f);
            boolean sliding = slip > 0.06f;
            value -= CLING_DRAIN * climbMul * (sliding ? SLIDE_MUL : 1f);
            Vec3 v = p.getDeltaMovement();
            if (v.y < -slip) p.setDeltaMovement(v.x * 0.6, -slip, v.z * 0.6);
            p.resetFallDistance();
            if (++gripTicks % 5 == 0) PacketDistributor.sendToServer(Net.Grip.INSTANCE);
        } else gripTicks = 0;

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
            value -= DRAIN * mul * (state == State.RESTED ? RESTED_DRAIN : 1f);
        } else if (cooldown == 0) {
            float mul = 1f + 0.15f * stamT;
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
     * Barra de 3 px con marco: amarillo vivo (descansada) / apagado (cansada), brillo arriba, muescas cada 10 %,
     * marca del 40 % cuando estás agotado, destello blanco al llenarse y parpadeo cuando se está acabando.
     */
    static void drawBar(GuiGraphics g, int x, int y, int w, float pt) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (exempt(p)) return;
        float v = Math.max(0f, Math.min(1f, prev + (value - prev) * pt));
        int h = 3, fill = Math.round(w * v);
        boolean low = value < 0.25f && value < prev && state != State.EXHAUSTED;
        int col = flash > 0 && (flash / 2) % 2 == 0 ? 0xFFFFFFFF
                : low && (tick / 3) % 2 == 0 ? 0xFF5A4A18
                : state == State.RESTED ? 0xFFFFD23C : state == State.TIRED ? 0xFFC8A030 : 0xFF8A7020;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xB0000000);
        g.fill(x, y, x + w, y + h, 0xFF24200E);
        if (fill > 0) {
            g.fill(x, y, x + fill, y + h, col);
            g.fill(x, y, x + fill, y + 1, brighter(brighter(col)));
            g.fill(x, y + h - 1, x + fill, y + h, Bars.mix(col, 0xFF000000, 0.3f));
            if (fill < w) g.fill(x + fill - 1, y, x + fill, y + h, brighter(brighter(col)));   // borde brillante al frente
        }
        for (int i = 1; i < 10; i++) {   // muescas
            int nx = x + w * i / 10;
            g.fill(nx, y, nx + 1, y + h, 0x50000000);
        }
        if (state == State.EXHAUSTED) {   // a partir de aquí puedes volver a correr
            int mx = x + Math.round(w * UNLOCK);
            g.fill(mx, y - 1, mx + 1, y + h + 1, 0xFFFFFFFF);
        }
    }

    private static int brighter(int c) {
        int r = Math.min(255, ((c >> 16) & 255) + 30), gg = Math.min(255, ((c >> 8) & 255) + 30), b = Math.min(255, (c & 255) + 30);
        return 0xFF000000 | (r << 16) | (gg << 8) | b;
    }
}
