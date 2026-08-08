package me.deecaad.weaponmechanics.mechanics;

import me.deecaad.core.file.MapConfigLike;
import me.deecaad.core.file.SerializeData;
import me.deecaad.core.file.SerializerException;
import me.deecaad.core.mechanics.CastData;
import me.deecaad.core.mechanics.conditions.Condition;
import me.deecaad.weaponmechanics.WeaponMechanics;
import me.deecaad.weaponmechanics.WeaponMechanicsAPI;
import me.deecaad.weaponmechanics.wrappers.EntityWrapper;
import me.deecaad.weaponmechanics.wrappers.HandData;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class HoldingWeaponCondition extends Condition {

    private enum Hand {
        ANY,
        MAIN_HAND,
        OFF_HAND
    }

    private static final String SNAPSHOT_PREFIX = "__wm_holdingweapon_";

    private final Hand hand;
    private final boolean sameEquip;
    private final Set<String> weapons;
    private final boolean whitelist;

    /**
     * Default constructor for serializer discovery.
     */
    public HoldingWeaponCondition() {
        this(Hand.ANY, false, Collections.emptySet(), true);
    }

    private HoldingWeaponCondition(Hand hand, boolean sameEquip, Set<String> weapons, boolean whitelist) {
        this.hand = Objects.requireNonNull(hand, "hand");
        this.sameEquip = sameEquip;
        this.weapons = weapons.isEmpty()
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(weapons));
        this.whitelist = whitelist;
    }

    private static String normalizeTitle(String title) {
        return title.trim().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean requiresPriming() {
        return sameEquip;
    }

    @Override
    public void prime(CastData cast) {
        if (!sameEquip)
            return;

        LivingEntity target = cast.getTarget();
        if (target == null)
            return;

        EntityEquipment equipment = target.getEquipment();
        if (equipment == null)
            return;

        EntityWrapper wrapper = WeaponMechanics.getInstance().getEntityWrapper(target, true);
        if (wrapper == null)
            return;

        Match match = findMatch(equipment, wrapper, hand);
        if (match != null)
            cast.placeholders().put(snapshotKey(target), Snapshot.from(match).encode());
    }

    @Override
    protected boolean isAllowed0(CastData cast) {
        LivingEntity target = cast.getTarget();
        if (target == null)
            return false;

        EntityEquipment equipment = target.getEquipment();
        if (equipment == null)
            return false;

        if (!sameEquip)
            return findMatch(equipment, null, hand) != null;

        EntityWrapper wrapper = WeaponMechanics.getInstance().getEntityWrapper(target, true);
        if (wrapper == null)
            return false;

        Snapshot snapshot = Snapshot.decode(cast.placeholders().get(snapshotKey(target)));
        if (snapshot == null)
            return false;

        Match current = findMatch(equipment, wrapper, snapshot.hand());
        return current != null && snapshot.matches(current);
    }

    private Match findMatch(EntityEquipment equipment, @Nullable EntityWrapper wrapper, Hand requestedHand) {
        if (requestedHand == Hand.MAIN_HAND) {
            HandData handData = wrapper == null ? null : wrapper.getMainHandData();
            return findMatch(equipment.getItemInMainHand(), handData, Hand.MAIN_HAND);
        }

        if (requestedHand == Hand.OFF_HAND) {
            HandData handData = wrapper == null ? null : wrapper.getOffHandData();
            return findMatch(equipment.getItemInOffHand(), handData, Hand.OFF_HAND);
        }

        HandData mainData = wrapper == null ? null : wrapper.getMainHandData();
        Match main = findMatch(equipment.getItemInMainHand(), mainData, Hand.MAIN_HAND);
        if (main != null)
            return main;

        HandData offData = wrapper == null ? null : wrapper.getOffHandData();
        return findMatch(equipment.getItemInOffHand(), offData, Hand.OFF_HAND);
    }

    private Match findMatch(ItemStack item, @Nullable HandData handData, Hand matchedHand) {
        String title = WeaponMechanicsAPI.getWeaponTitle(item);
        if (title == null)
            return null;

        title = normalizeTitle(title);
        if (!matchesWeaponFilter(title))
            return null;

        long equipTime = handData == null ? 0L : handData.getLastEquipTime();
        return new Match(matchedHand, title, equipTime);
    }

    private boolean matchesWeaponFilter(String title) {
        if (weapons.isEmpty())
            return true;

        return whitelist == weapons.contains(title);
    }

    private String snapshotKey(LivingEntity target) {
        return SNAPSHOT_PREFIX + System.identityHashCode(this) + "_" + target.getUniqueId();
    }

    @Override
    public @NotNull NamespacedKey getKey() {
        return new NamespacedKey(WeaponMechanics.getInstance(), "holdingweapon");
    }

    @Override
    public String getWikiLink() {
        return "https://cjcrafter.gitbook.io/mechanics/integrations/weaponmechanics#holdingweapon";
    }

    @NotNull
    @Override
    public Condition serialize(SerializeData data) throws SerializerException {
        Hand hand = parseHand(data);
        boolean sameEquip = getBool(data, false, "sameEquip", "SameEquip", "Same_Equip");
        boolean whitelist = getBool(data, true, "whitelist", "Whitelist");
        Set<String> weapons = parseWeapons(data);

        return applyParentArgs(data, new HoldingWeaponCondition(hand, sameEquip, weapons, whitelist));
    }

    private static boolean getBool(SerializeData data, boolean def, String... keys) throws SerializerException {
        for (String key : keys) {
            if (data.has(key))
                return data.of(key).getBool().orElse(def);
        }
        return def;
    }

    private static Hand parseHand(SerializeData data) throws SerializerException {
        for (String key : List.of("hand", "Hand")) {
            if (!data.has(key))
                continue;

            Optional<String> raw = data.of(key).get(String.class);
            if (raw.isEmpty())
                return Hand.ANY;

            return switch (raw.get().trim().toLowerCase(Locale.ROOT)) {
                case "any" -> Hand.ANY;
                case "mainhand", "main_hand", "main-hand" -> Hand.MAIN_HAND;
                case "offhand", "off_hand", "off-hand" -> Hand.OFF_HAND;
                default -> throw data.exception(key,
                        "Unknown hand '" + raw.get() + "'. Expected any, mainHand, or offHand.");
            };
        }

        return Hand.ANY;
    }

    private static Set<String> parseWeapons(SerializeData data) throws SerializerException {
        String key = null;
        if (data.has("weapons"))
            key = "weapons";
        else if (data.has("Weapons"))
            key = "Weapons";

        if (key == null)
            return Collections.emptySet();

        Object raw = data.of(key).get(Object.class).orElse(null);
        if (raw == null)
            return Collections.emptySet();

        if (!(raw instanceof List<?> list))
            throw data.exception(key, "Expected a list of weapon titles, for example weapons=[AUG, AK_47].");

        Set<String> parsed = new LinkedHashSet<>();
        for (int i = 0; i < list.size(); i++) {
            Object entry = list.get(i);
            if (entry instanceof MapConfigLike.Holder holder)
                entry = holder.value();

            if (entry == null)
                throw data.listException(key, i, "Weapon title cannot be null.");

            String input = entry.toString().trim();
            if (input.isEmpty())
                throw data.listException(key, i, "Weapon title cannot be empty.");

            if (input.startsWith("[") && input.endsWith("]") && input.length() >= 2)
                input = input.substring(1, input.length() - 1).trim();

            parsed.add(normalizeTitle(input));
        }

        return parsed.isEmpty()
                ? Collections.emptySet()
                : Collections.unmodifiableSet(parsed);
    }

    private record Match(Hand hand, String title, long equipTime) {
    }

    private record Snapshot(Hand hand, String title, long equipTime) {

        private static Snapshot from(Match match) {
            return new Snapshot(match.hand(), match.title(), match.equipTime());
        }

        private String encode() {
            return hand.name() + "|" + equipTime + "|" + title;
        }

        private static Snapshot decode(String raw) {
            if (raw == null || raw.isEmpty())
                return null;

            String[] split = raw.split("\\|", 3);
            if (split.length != 3)
                return null;

            try {
                return new Snapshot(Hand.valueOf(split[0]), split[2], Long.parseLong(split[1]));
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }

        private boolean matches(Match match) {
            return hand == match.hand()
                    && equipTime == match.equipTime()
                    && Objects.equals(title, match.title());
        }
    }
}
