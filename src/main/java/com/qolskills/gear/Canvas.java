package com.qolskills.gear;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cuadro de imagen: se cuelga en paredes, techos o suelos, crece hacia la derecha y hacia arriba (1..32 bloques) y
 * muestra una imagen (o GIF) pegada del portapapeles, original o con filtro pixel art. Marco de color sólido o sin marco;
 * se puede volver irrompible (hay que desactivarlo en su menú para romperlo). La posición es el centro de la cara del
 * bloque de abajo a la izquierda.
 */
public class Canvas extends Entity {
    private static final EntityDataAccessor<Integer> FACING = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> W = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> H = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> IMAGE = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> FILTER = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FIT = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.INT);
    /** "Arriba" de la imagen en suelos y techos (dirección horizontal, 2D). */
    private static final EntityDataAccessor<Integer> UP = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.INT);
    /** Color del marco (RGB) o -1 = sin marco. */
    private static final EntityDataAccessor<Integer> FRAME = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LOCK = SynchedEntityData.defineId(Canvas.class, EntityDataSerializers.BOOLEAN);
    public static final int DEFAULT_FRAME = 0x4A3222;
    /** Filtros: 0 original, 1 pixel 16, 2 pixel 32, 3 pixel 8, 4 pixel 64, 5 pixel 128, 6 pixel 256 (píxeles por bloque). */
    public static final int MAX = 32, FILTERS = 7;
    /**
     * Ajuste: 0 recortar (al centro), 1 escala original (eliges el alto y el ancho sale de la imagen), 2 recortar a 16:9,
     * 3 forzar al tamaño (se ve entera, lo que sobra transparente), 4 estirar.
     */
    public static final int FITS = 5;
    /** Alto/ancho de la imagen (0 = sin imagen); solo en el servidor. */
    private float aspect;

    public Canvas(EntityType<? extends Canvas> t, Level l) {
        super(t, l);
        noPhysics = true;
    }

    public Direction facing() { return Direction.from3DDataValue(entityData.get(FACING)); }
    public int frame() { return entityData.get(FRAME); }
    public boolean locked() { return entityData.get(LOCK); }

    /** Hacia dónde queda la derecha y el arriba de la imagen. */
    public Direction up() { return facing().getAxis().isHorizontal() ? Direction.UP : facing() == Direction.UP ? upDir() : upDir().getOpposite(); }

    private Direction upDir() { return Direction.from2DDataValue(entityData.get(UP)); }

    public Direction right() {
        Direction f = facing();
        if (f.getAxis().isHorizontal()) return f.getCounterClockWise();
        // derecha = arriba x normal
        var u = up().getNormal(); var n = f.getNormal();
        return Direction.getNearest(u.getY() * n.getZ() - u.getZ() * n.getY(), u.getZ() * n.getX() - u.getX() * n.getZ(), u.getX() * n.getY() - u.getY() * n.getX());
    }
    public int w() { return entityData.get(W); }
    public int h() { return entityData.get(H); }
    public String image() { return entityData.get(IMAGE); }
    public int filter() { return entityData.get(FILTER); }
    public int fit() { return entityData.get(FIT); }

    public static int resolution(int filter) {
        return switch (filter) { case 1 -> 16; case 2 -> 32; case 3 -> 8; case 4 -> 64; case 5 -> 128; case 6 -> 256; default -> 0; };
    }

    public void setAspect(float a) { aspect = a; edit(w(), h(), filter(), fit()); }

    /** f = cara donde se pone; look = hacia dónde mira el jugador (para orientar la imagen en suelos y techos). */
    public void setup(Direction f, Direction look) {
        entityData.set(FACING, f.get3DDataValue());
        entityData.set(UP, (look.getAxis().isHorizontal() ? look : Direction.NORTH).get2DDataValue());
        refresh();
    }

    public void edit(int w, int h, int filter, int fit) { edit(w, h, filter, fit, frame(), locked()); }

    public void edit(int w, int h, int filter, int fit, int frame, boolean lock) {
        w = Math.max(1, Math.min(MAX, w));
        h = Math.max(1, Math.min(MAX, h));
        fit = Math.floorMod(fit, FITS);
        if (fit == 1 && aspect > 0) w = Math.max(1, Math.min(MAX, (int) Math.floor(h / aspect + 0.25f)));   // la proporción más cercana sin pasarse
        else if (fit == 2) h = Math.round(w * 9 / 16f);
        entityData.set(FRAME, frame < 0 ? -1 : frame & 0xFFFFFF);
        entityData.set(LOCK, lock);
        entityData.set(W, w);
        entityData.set(H, Math.max(1, Math.min(MAX, h)));
        entityData.set(FILTER, Math.floorMod(filter, FILTERS));
        entityData.set(FIT, fit);
        refresh();
    }

    public void setImage(String hash) { entityData.set(IMAGE, hash); }

    /** Imagen y ajustes para guardarlos en el objeto al romperlo. */
    CompoundTag saved() {
        CompoundTag t = new CompoundTag();
        t.putInt("W", w()); t.putInt("H", h()); t.putString("Image", image()); t.putInt("Filter", filter()); t.putInt("Fit", fit());
        t.putInt("Frame", frame()); t.putBoolean("Lock", locked()); t.putFloat("Aspect", aspect);
        return t;
    }

    /** Al ponerlo: los ajustes que traía el objeto (la imagen solo si sigue en el servidor). */
    void restore(CompoundTag t) {
        aspect = t.getFloat("Aspect");
        String img = t.getString("Image");
        if (!img.isEmpty() && level().getServer() != null && Canvases.has(level().getServer(), img)) setImage(img);
        edit(t.getInt("W"), t.getInt("H"), t.getInt("Filter"), t.getInt("Fit"), t.contains("Frame") ? t.getInt("Frame") : DEFAULT_FRAME, t.getBoolean("Lock"));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(FACING, Direction.SOUTH.get2DDataValue());
        b.define(W, 1);
        b.define(H, 1);
        b.define(IMAGE, "");
        b.define(FILTER, 0);
        b.define(FIT, 0);
        b.define(UP, Direction.NORTH.get2DDataValue());
        b.define(FRAME, DEFAULT_FRAME);
        b.define(LOCK, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == FACING || key == W || key == H || key == UP) refresh();
    }

    private void refresh() { setBoundingBox(makeBoundingBox()); }

    @Override
    protected AABB makeBoundingBox() {
        if (entityData == null) return super.makeBoundingBox();
        Direction f = facing(), r = right(), u = up();
        Vec3 o = position(), rv = Vec3.atLowerCornerOf(r.getNormal()), uv = Vec3.atLowerCornerOf(u.getNormal()), nv = Vec3.atLowerCornerOf(f.getNormal());
        double t = 1 / 16.0;
        Vec3 a = o.add(rv.scale(-0.5)).add(uv.scale(-0.5));
        Vec3 b = o.add(rv.scale(w() - 0.5)).add(uv.scale(h() - 0.5)).add(nv.scale(t));
        return new AABB(a, b);
    }

    @Override
    public void tick() {   // si el admin borró la imagen de images/, el cuadro se queda vacío
        if (!level().isClientSide && tickCount % 200 == 37 && !image().isEmpty() && level().getServer() != null && !Canvases.has(level().getServer(), image()))
            setImage("");
    }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isNoGravity() { return true; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || isRemoved() || !(src.getEntity() instanceof Player p)) return false;
        if (locked()) {   // irrompible: primero se desactiva en su menú
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("qolskills.canvas.locked").withColor(0xFFC060), true);
            return false;
        }
        if (!p.getAbilities().instabuild || !image().isEmpty()) spawnAtLocation(CanvasItem.of(this));   // con su imagen y ajustes
        discard();
        return true;
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()) return InteractionResult.PASS;
        if (p instanceof ServerPlayer sp) Canvases.open(sp, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        entityData.set(FACING, t.contains("Facing3") ? t.getInt("Facing3") : Direction.from2DDataValue(t.getInt("Facing")).get3DDataValue());
        entityData.set(UP, t.getInt("Up"));
        entityData.set(FRAME, t.contains("Frame") ? t.getInt("Frame") : DEFAULT_FRAME);
        entityData.set(LOCK, t.getBoolean("Lock"));
        entityData.set(W, Math.max(1, t.getInt("W")));
        entityData.set(H, Math.max(1, t.getInt("H")));
        entityData.set(IMAGE, t.getString("Image"));
        entityData.set(FILTER, t.getInt("Filter"));
        entityData.set(FIT, t.getInt("Fit"));
        aspect = t.getFloat("Aspect");
        refresh();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putInt("Facing3", entityData.get(FACING));
        t.putInt("Up", entityData.get(UP));
        t.putInt("Frame", frame());
        t.putBoolean("Lock", locked());
        t.putInt("W", w());
        t.putInt("H", h());
        t.putString("Image", image());
        t.putInt("Filter", filter());
        t.putInt("Fit", fit());
        t.putFloat("Aspect", aspect);
    }
}
