package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Wire format of the sections that edit data components: Equipment, Food and Weapon; the twin of the plugin's
 * {@code ComponentCodec}. Each component starts with its {@code VarInt mode} ({@link ComponentMode} id); the
 * values follow in every mode.
 *
 * <pre>
 * Equipment = VarInt mode, String slot, String equipSound, String assetId, String cameraOverlay,
 *             Boolean hasAllowedEntities, [VarInt n, String[n]],
 *             Boolean dispensable, Boolean swappable, Boolean damageOnHurt, Boolean equipOnInteract,
 *             Boolean canBeSheared, String shearSound
 *
 * Food      = FoodComponent, ConsumableComponent, RemainderComponent
 *   FoodComponent       = VarInt mode, VarInt nutrition, Float saturation, Boolean canAlwaysEat
 *   ConsumableComponent = VarInt mode, Float consumeSeconds, String animation, String sound, Boolean particles,
 *                         VarInt n, ConsumeEffect[n]
 *   RemainderComponent  = VarInt mode, Boolean hasCurrent, [String type, VarInt amount],
 *                         VarInt slot (-1 for none), VarLong fingerprint
 *   ConsumeEffect       = VarInt kind, then by kind:
 *                           0 apply:    Float probability, VarInt n, Effect[n]
 *                           1 remove:   VarInt n, String[n] effectKeys
 *                           2 clear:    (nothing)
 *                           3 teleport: Float diameter
 *                           4 sound:    String sound
 *
 * Weapon    = KineticComponent, PiercingComponent
 *   KineticComponent  = VarInt mode, VarInt delayTicks, VarInt contactCooldownTicks, Float damageMultiplier,
 *                       Float forwardMovement, String sound, String hitSound,
 *                       Condition dismount, Condition knockback, Condition damage
 *   Condition         = Boolean present, [VarInt maxDurationTicks, Float minSpeed, Float minRelativeSpeed]
 *   PiercingComponent = VarInt mode, Boolean dealsKnockback, Boolean dismounts, String sound, String hitSound
 * </pre>
 *
 * <p>An empty sound or key string means none.
 */
final class ComponentCodec {

    private ComponentCodec() {
    }

    // ---------- Equipment ----------

    static EquipmentData readEquipment(PacketByteBuf buf) {
        ComponentMode mode = BufIo.readMode(buf);
        String slot = BufIo.readId(buf);
        String equipSound = BufIo.readId(buf);
        String assetId = BufIo.readId(buf);
        String cameraOverlay = BufIo.readId(buf);
        List<String> allowed = buf.readBoolean()
                ? ItemData.readStrings(buf, NBTManagerProtocol.MAX_ENTRIES, NBTManagerProtocol.MAX_ID_BYTES) : null;
        boolean dispensable = buf.readBoolean();
        boolean swappable = buf.readBoolean();
        boolean damageOnHurt = buf.readBoolean();
        boolean equipOnInteract = buf.readBoolean();
        boolean canBeSheared = buf.readBoolean();
        return new EquipmentData(mode, slot, equipSound, assetId, cameraOverlay, allowed, dispensable, swappable,
                damageOnHurt, equipOnInteract, canBeSheared, BufIo.readId(buf));
    }

    static void writeEquipment(PacketByteBuf buf, EquipmentData data) {
        BufIo.writeMode(buf, data.mode());
        BufIo.writeId(buf, data.slot());
        BufIo.writeId(buf, data.equipSound());
        BufIo.writeId(buf, data.assetId());
        BufIo.writeId(buf, data.cameraOverlay());
        List<String> allowed = data.allowedEntities();
        buf.writeBoolean(allowed != null);
        if (allowed != null) {
            BufIo.writeStrings(buf, allowed, NBTManagerProtocol.MAX_ENTRIES);
        }
        buf.writeBoolean(data.dispensable());
        buf.writeBoolean(data.swappable());
        buf.writeBoolean(data.damageOnHurt());
        buf.writeBoolean(data.equipOnInteract());
        buf.writeBoolean(data.canBeSheared());
        BufIo.writeId(buf, data.shearSound());
    }

    // ---------- Food ----------

    static FoodData readFood(PacketByteBuf buf) {
        ComponentMode foodMode = BufIo.readMode(buf);
        int nutrition = buf.readVarInt();
        float saturation = finite(buf.readFloat());
        FoodData.Food food = new FoodData.Food(foodMode, nutrition, saturation, buf.readBoolean());

        ComponentMode consumeMode = BufIo.readMode(buf);
        float seconds = finite(buf.readFloat());
        String animation = BufIo.readId(buf);
        String sound = BufIo.readId(buf);
        boolean particles = buf.readBoolean();
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_CONSUME_EFFECTS);
        List<FoodData.ConsumeEffect> effects = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            effects.add(readConsumeEffect(buf));
        }
        FoodData.Consumable consumable = new FoodData.Consumable(consumeMode, seconds, animation, sound, particles,
                List.copyOf(effects));

        ComponentMode remainderMode = BufIo.readMode(buf);
        FoodData.Held current = null;
        if (buf.readBoolean()) {
            String type = BufIo.readId(buf);
            current = new FoodData.Held(type, buf.readVarInt());
        }
        int slot = buf.readVarInt();
        FoodData.Remainder remainder = new FoodData.Remainder(remainderMode, current, slot, buf.readVarLong());
        return new FoodData(food, consumable, remainder);
    }

    static void writeFood(PacketByteBuf buf, FoodData data) {
        FoodData.Food food = data.food();
        BufIo.writeMode(buf, food.mode());
        buf.writeVarInt(food.nutrition());
        buf.writeFloat(food.saturation());
        buf.writeBoolean(food.canAlwaysEat());

        FoodData.Consumable consumable = data.consumable();
        BufIo.writeMode(buf, consumable.mode());
        buf.writeFloat(consumable.consumeSeconds());
        BufIo.writeId(buf, consumable.animation());
        BufIo.writeId(buf, consumable.sound());
        buf.writeBoolean(consumable.particles());
        NBTManagerProtocol.writeCount(buf, consumable.effects().size(), NBTManagerProtocol.MAX_CONSUME_EFFECTS);
        for (FoodData.ConsumeEffect effect : consumable.effects()) {
            writeConsumeEffect(buf, effect);
        }

        FoodData.Remainder remainder = data.remainder();
        BufIo.writeMode(buf, remainder.mode());
        FoodData.Held current = remainder.current();
        buf.writeBoolean(current != null);
        if (current != null) {
            BufIo.writeId(buf, current.type());
            buf.writeVarInt(current.amount());
        }
        buf.writeVarInt(remainder.slot());
        buf.writeVarLong(remainder.fingerprint());
    }

    private static void writeConsumeEffect(PacketByteBuf buf, FoodData.ConsumeEffect effect) {
        buf.writeVarInt(effect.kind());
        switch (effect.kind()) {
            case FoodData.ConsumeEffect.APPLY_EFFECTS -> {
                buf.writeFloat(effect.probability());
                BufIo.writeEffects(buf, effect.effects());
            }
            case FoodData.ConsumeEffect.REMOVE_EFFECTS ->
                    BufIo.writeStrings(buf, effect.removed(), NBTManagerProtocol.MAX_EFFECTS);
            case FoodData.ConsumeEffect.CLEAR_EFFECTS -> {
                // Nothing follows the kind.
            }
            case FoodData.ConsumeEffect.TELEPORT -> buf.writeFloat(effect.diameter());
            case FoodData.ConsumeEffect.PLAY_SOUND -> BufIo.writeId(buf, effect.sound());
            default -> throw new IllegalArgumentException("Unknown consume effect kind " + effect.kind());
        }
    }

    private static FoodData.ConsumeEffect readConsumeEffect(PacketByteBuf buf) {
        int kind = buf.readVarInt();
        return switch (kind) {
            case FoodData.ConsumeEffect.APPLY_EFFECTS -> {
                float probability = finite(buf.readFloat());
                yield new FoodData.ConsumeEffect(kind, probability, BufIo.readEffects(buf), List.of(), 0f, "");
            }
            case FoodData.ConsumeEffect.REMOVE_EFFECTS -> new FoodData.ConsumeEffect(kind, 0f, List.of(),
                    ItemData.readStrings(buf, NBTManagerProtocol.MAX_EFFECTS, NBTManagerProtocol.MAX_ID_BYTES),
                    0f, "");
            case FoodData.ConsumeEffect.CLEAR_EFFECTS ->
                    new FoodData.ConsumeEffect(kind, 0f, List.of(), List.of(), 0f, "");
            case FoodData.ConsumeEffect.TELEPORT ->
                    new FoodData.ConsumeEffect(kind, 0f, List.of(), List.of(), finite(buf.readFloat()), "");
            case FoodData.ConsumeEffect.PLAY_SOUND ->
                    new FoodData.ConsumeEffect(kind, 0f, List.of(), List.of(), 0f, BufIo.readId(buf));
            default -> throw new IllegalArgumentException("Unknown consume effect kind " + kind);
        };
    }

    // ---------- Weapon ----------

    static WeaponData readWeapon(PacketByteBuf buf) {
        ComponentMode mode = BufIo.readMode(buf);
        int delay = buf.readVarInt();
        int cooldown = buf.readVarInt();
        float multiplier = finite(buf.readFloat());
        float forward = finite(buf.readFloat());
        String sound = BufIo.readId(buf);
        String hitSound = BufIo.readId(buf);
        WeaponData.Condition dismount = readCondition(buf);
        WeaponData.Condition knockback = readCondition(buf);
        WeaponData.Condition damage = readCondition(buf);
        WeaponData.Kinetic kinetic = new WeaponData.Kinetic(mode, delay, cooldown, multiplier, forward, sound,
                hitSound, dismount, knockback, damage);

        ComponentMode piercingMode = BufIo.readMode(buf);
        boolean dealsKnockback = buf.readBoolean();
        boolean dismounts = buf.readBoolean();
        String piercingSound = BufIo.readId(buf);
        WeaponData.Piercing piercing = new WeaponData.Piercing(piercingMode, dealsKnockback, dismounts,
                piercingSound, BufIo.readId(buf));
        return new WeaponData(kinetic, piercing);
    }

    static void writeWeapon(PacketByteBuf buf, WeaponData data) {
        WeaponData.Kinetic kinetic = data.kinetic();
        BufIo.writeMode(buf, kinetic.mode());
        buf.writeVarInt(kinetic.delayTicks());
        buf.writeVarInt(kinetic.contactCooldownTicks());
        buf.writeFloat(kinetic.damageMultiplier());
        buf.writeFloat(kinetic.forwardMovement());
        BufIo.writeId(buf, kinetic.sound());
        BufIo.writeId(buf, kinetic.hitSound());
        writeCondition(buf, kinetic.dismount());
        writeCondition(buf, kinetic.knockback());
        writeCondition(buf, kinetic.damage());

        WeaponData.Piercing piercing = data.piercing();
        BufIo.writeMode(buf, piercing.mode());
        buf.writeBoolean(piercing.dealsKnockback());
        buf.writeBoolean(piercing.dismounts());
        BufIo.writeId(buf, piercing.sound());
        BufIo.writeId(buf, piercing.hitSound());
    }

    private static void writeCondition(PacketByteBuf buf, WeaponData.@Nullable Condition condition) {
        buf.writeBoolean(condition != null);
        if (condition != null) {
            buf.writeVarInt(condition.maxDurationTicks());
            buf.writeFloat(condition.minSpeed());
            buf.writeFloat(condition.minRelativeSpeed());
        }
    }

    private static WeaponData.@Nullable Condition readCondition(PacketByteBuf buf) {
        if (!buf.readBoolean()) {
            return null;
        }
        int ticks = buf.readVarInt();
        float minSpeed = finite(buf.readFloat());
        return new WeaponData.Condition(ticks, minSpeed, finite(buf.readFloat()));
    }

    /** Replaces NaN and infinities from the network with zero. */
    private static float finite(float value) {
        return Float.isFinite(value) ? value : 0f;
    }
}
