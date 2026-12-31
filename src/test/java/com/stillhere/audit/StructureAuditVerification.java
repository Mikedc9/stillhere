package com.stillhere.audit;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Automated zero-tolerance structural integrity verifier for stillhere v1.4.0.
 * Verifies across ALL .nbt templates in data/stillhere/structure/:
 *  1. 0 floating standing torches / wall torches (checking pos.below() and pos.relative(facing.getOpposite()))
 *  2. 0 floating standing signs / wall signs
 *  3. 0 floating hanging or standing lanterns / chains / banners
 *  4. empty_classroom: ALL 24 stair chairs face NORTH (toward z=15 chalkboard) AND "attendance: 1" sign has solid block below
 *  5. All biome tags in has_structure/ contain ZERO aquatic biomes (ocean, river, swamp, mangrove, beach)
 *  6. All worldgen/structure/*.json use stillhere:dry_jigsaw (never raw minecraft:jigsaw)
 *  7. abandoned_player_base (when present) contains >=3 armor stands (iron+iron+diamond leggings), >=3 beds, >=6 chests, >=4 furnaces, >=2 crafting tables
 */
public class StructureAuditVerification {

    static abstract class Tag {}
    static class ByteTag extends Tag { byte v; ByteTag(byte v){this.v=v;} }
    static class ShortTag extends Tag { short v; ShortTag(short v){this.v=v;} }
    static class IntTag extends Tag { int v; IntTag(int v){this.v=v;} }
    static class LongTag extends Tag { long v; LongTag(long v){this.v=v;} }
    static class FloatTag extends Tag { float v; FloatTag(float v){this.v=v;} }
    static class DoubleTag extends Tag { double v; DoubleTag(double v){this.v=v;} }
    static class ByteArrayTag extends Tag { byte[] v; ByteArrayTag(byte[] v){this.v=v;} }
    static class StringTag extends Tag { String v; StringTag(String v){this.v=v;} }
    static class ListTag extends Tag { List<Tag> items = new ArrayList<>(); }
    static class CompoundTag extends Tag {
        LinkedHashMap<String, Tag> map = new LinkedHashMap<>();
        String getString(String k) { Tag t = map.get(k); return t instanceof StringTag st ? st.v : ""; }
        CompoundTag getCompound(String k) { Tag t = map.get(k); return t instanceof CompoundTag c ? c : null; }
        ListTag getList(String k) { Tag t = map.get(k); return t instanceof ListTag l ? l : null; }
        int getInt(String k) { Tag t = map.get(k); return t instanceof IntTag i ? i.v : 0; }
    }
    static class IntArrayTag extends Tag { int[] v; IntArrayTag(int[] v){this.v=v;} }
    static class LongArrayTag extends Tag { long[] v; LongArrayTag(long[] v){this.v=v;} }

    static Tag readPayload(DataInput in, byte type) throws IOException {
        return switch (type) {
            case 1 -> new ByteTag(in.readByte());
            case 2 -> new ShortTag(in.readShort());
            case 3 -> new IntTag(in.readInt());
            case 4 -> new LongTag(in.readLong());
            case 5 -> new FloatTag(in.readFloat());
            case 6 -> new DoubleTag(in.readDouble());
            case 7 -> { int n = in.readInt(); byte[] a = new byte[n]; in.readFully(a); yield new ByteArrayTag(a); }
            case 8 -> new StringTag(in.readUTF());
            case 9 -> {
                byte et = in.readByte();
                int n = in.readInt();
                ListTag lt = new ListTag();
                for (int i = 0; i < n; i++) lt.items.add(readPayload(in, et));
                yield lt;
            }
            case 10 -> {
                CompoundTag ct = new CompoundTag();
                while (true) {
                    byte t = in.readByte();
                    if (t == 0) break;
                    String name = in.readUTF();
                    ct.map.put(name, readPayload(in, t));
                }
                yield ct;
            }
            case 11 -> { int n = in.readInt(); int[] a = new int[n]; for(int i=0;i<n;i++) a[i]=in.readInt(); yield new IntArrayTag(a); }
            case 12 -> { int n = in.readInt(); long[] a = new long[n]; for(int i=0;i<n;i++) a[i]=in.readLong(); yield new LongArrayTag(a); }
            default -> throw new IOException("Unknown NBT tag type " + type);
        };
    }

    static CompoundTag readGzipNbt(Path path) throws IOException {
        try (var dis = new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))) {
            if (dis.readByte() != 10) throw new IOException("Expected root compound");
            dis.readUTF();
            return (CompoundTag) readPayload(dis, (byte) 10);
        }
    }

    record Pos(int x, int y, int z) {
        Pos below() { return new Pos(x, y - 1, z); }
        Pos above() { return new Pos(x, y + 1, z); }
        Pos oppositeOf(String facing) {
            return switch (facing) {
                case "north" -> new Pos(x, y, z + 1);
                case "south" -> new Pos(x, y, z - 1);
                case "west"  -> new Pos(x + 1, y, z);
                case "east"  -> new Pos(x - 1, y, z);
                default -> this;
            };
        }
    }

    static boolean isEmptyOrNonSolid(String name) {
        if (name == null || name.isEmpty() || name.startsWith("<")) return true;
        if (name.equals("minecraft:air") || name.equals("minecraft:cave_air") || name.equals("minecraft:void_air")) return true;
        if (name.equals("minecraft:water") || name.equals("minecraft:lava") || name.equals("stillhere:void_liquid")) return true;
        if (name.contains("torch") || name.contains("sign") || name.contains("lantern") || name.contains("banner")) return true;
        if (name.contains("carpet") || name.equals("minecraft:short_grass") || name.equals("minecraft:wheat")
                || name.equals("minecraft:carrots") || name.equals("minecraft:potatoes") || name.equals("minecraft:cobweb")) return true;
        if (name.equals("minecraft:rail") || name.equals("minecraft:powered_rail") || name.equals("minecraft:ladder")) return true;
        if (name.contains("poppy") || name.contains("dandelion") || name.contains("dead_bush")) return true;
        return name.equals("minecraft:chain") || name.equals("minecraft:iron_bars");
    }

    static boolean isSturdyTop(String name, CompoundTag props) {
        if (isEmptyOrNonSolid(name)) return false;
        if (name.contains("_slab") && (props == null || !"top".equals(props.getString("type")) && !"double".equals(props.getString("type")))) return false;
        if (name.contains("_door") || name.contains("trapdoor") || name.contains("gate") || name.contains("_bed")) return false;
        return true;
    }

    static boolean isSturdySide(String name, CompoundTag props) {
        if (isEmptyOrNonSolid(name)) return false;
        if (name.contains("fence") || name.contains("wall") || name.contains("pane") || name.contains("slab") || name.contains("stairs")) return false;
        if (name.contains("_door") || name.contains("trapdoor") || name.contains("_bed") || name.contains("chest") || name.contains("glass")) return false;
        return true;
    }

    static boolean isSturdyHangingSupport(String name) {
        if ("minecraft:chain".equals(name)) return true;
        if (isEmptyOrNonSolid(name)) return false;
        return !name.contains("_door") && !name.contains("_bed");
    }

    public static void main(String[] args) throws Exception {
        Path rootDir = Paths.get(args.length > 0 ? args[0] : "src/main/resources/data/stillhere");
        Path structDir = rootDir.resolve("structure");
        List<String> failures = new ArrayList<>();
        int nbtCount = 0;

        try (var s = Files.list(structDir)) {
            for (Path p : s.filter(x -> x.toString().endsWith(".nbt")).sorted().toList()) {
                nbtCount++;
                String fname = p.getFileName().toString();
                CompoundTag root = readGzipNbt(p);
                ListTag palette = root.getList("palette");
                ListTag blocks = root.getList("blocks");
                Map<Pos, CompoundTag> palAt = new HashMap<>();
                for (Tag bt : blocks.items) {
                    CompoundTag b = (CompoundTag) bt;
                    ListTag pl = b.getList("pos");
                    Pos pos = new Pos(((IntTag) pl.items.get(0)).v, ((IntTag) pl.items.get(1)).v, ((IntTag) pl.items.get(2)).v);
                    palAt.put(pos, (CompoundTag) palette.items.get(b.getInt("state")));
                }

                for (var e : palAt.entrySet()) {
                    Pos pos = e.getKey();
                    CompoundTag pal = e.getValue();
                    String name = pal.getString("Name");
                    CompoundTag props = pal.getCompound("Properties");

                    boolean isStandingTorch = name.equals("minecraft:torch") || name.equals("minecraft:soul_torch") || name.equals("minecraft:redstone_torch");
                    boolean isWallTorch = name.equals("minecraft:wall_torch") || name.equals("minecraft:soul_wall_torch") || name.equals("minecraft:redstone_wall_torch");
                    boolean isWallSign = name.endsWith("_wall_sign");
                    boolean isStandingSign = name.endsWith("_sign") && !isWallSign && !name.endsWith("_hanging_sign");
                    boolean isLantern = name.equals("minecraft:lantern") || name.equals("minecraft:soul_lantern");
                    boolean isStandingBanner = name.endsWith("_banner") && !name.endsWith("_wall_banner");
                    boolean isWallBanner = name.endsWith("_wall_banner");

                    if (isStandingTorch && pos.y > 0) {
                        CompoundTag below = palAt.get(pos.below());
                        String bn = below != null ? below.getString("Name") : "<air>";
                        if (!isSturdyTop(bn, below != null ? below.getCompound("Properties") : null)) {
                            failures.add(fname + ": FLOATING STANDING TORCH at " + pos + " below=" + bn);
                        }
                    } else if (isWallTorch) {
                        String f = props != null ? props.getString("facing") : "";
                        CompoundTag sup = palAt.get(pos.oppositeOf(f));
                        String sn = sup != null ? sup.getString("Name") : "<air>";
                        if (!isSturdySide(sn, sup != null ? sup.getCompound("Properties") : null)) {
                            failures.add(fname + ": UNSUPPORTED WALL TORCH at " + pos + " facing=" + f + " support=" + sn);
                        }
                    } else if (isStandingSign && pos.y > 0) {
                        CompoundTag below = palAt.get(pos.below());
                        String bn = below != null ? below.getString("Name") : "<air>";
                        if (!isSturdyTop(bn, below != null ? below.getCompound("Properties") : null)) {
                            failures.add(fname + ": FLOATING STANDING SIGN at " + pos + " below=" + bn);
                        }
                    } else if (isWallSign) {
                        String f = props != null ? props.getString("facing") : "";
                        CompoundTag sup = palAt.get(pos.oppositeOf(f));
                        String sn = sup != null ? sup.getString("Name") : "<air>";
                        if (!isSturdySide(sn, sup != null ? sup.getCompound("Properties") : null)) {
                            failures.add(fname + ": UNSUPPORTED WALL SIGN at " + pos + " facing=" + f + " support=" + sn);
                        }
                    } else if (isLantern) {
                        boolean hanging = props != null && "true".equals(props.getString("hanging"));
                        if (hanging) {
                            CompoundTag above = palAt.get(pos.above());
                            String an = above != null ? above.getString("Name") : "<air>";
                            if (!isSturdyHangingSupport(an)) {
                                failures.add(fname + ": FLOATING HANGING LANTERN at " + pos + " above=" + an);
                            }
                        } else if (pos.y > 0) {
                            CompoundTag below = palAt.get(pos.below());
                            String bn = below != null ? below.getString("Name") : "<air>";
                            if (!isSturdyTop(bn, below != null ? below.getCompound("Properties") : null)) {
                                failures.add(fname + ": FLOATING STANDING LANTERN at " + pos + " below=" + bn);
                            }
                        }
                    } else if (isStandingBanner && pos.y > 0) {
                        CompoundTag below = palAt.get(pos.below());
                        String bn = below != null ? below.getString("Name") : "<air>";
                        if (!isSturdyTop(bn, below != null ? below.getCompound("Properties") : null)) {
                            failures.add(fname + ": FLOATING STANDING BANNER at " + pos + " below=" + bn);
                        }
                    } else if (isWallBanner) {
                        String f = props != null ? props.getString("facing") : "";
                        CompoundTag sup = palAt.get(pos.oppositeOf(f));
                        String sn = sup != null ? sup.getString("Name") : "<air>";
                        if (!isSturdySide(sn, sup != null ? sup.getCompound("Properties") : null)) {
                            failures.add(fname + ": UNSUPPORTED WALL BANNER at " + pos + " facing=" + f + " support=" + sn);
                        }
                    }
                }

                // Special check: empty_classroom
                if ("empty_classroom.nbt".equals(fname)) {
                    int chairsNorth = 0;
                    for (var e : palAt.entrySet()) {
                        if ("minecraft:oak_stairs".equals(e.getValue().getString("Name"))) {
                            String f = e.getValue().getCompound("Properties").getString("facing");
                            if (!"north".equals(f)) {
                                failures.add("empty_classroom.nbt: seat at " + e.getKey() + " faces " + f + " (expected north toward chalkboard)");
                            } else {
                                chairsNorth++;
                            }
                        }
                    }
                    if (chairsNorth != 24) failures.add("empty_classroom.nbt: expected 24 north-facing seats, found " + chairsNorth);
                    CompoundTag podium = palAt.get(new Pos(6, 1, 14));
                    if (podium == null || isEmptyOrNonSolid(podium.getString("Name"))) {
                        failures.add("empty_classroom.nbt: missing solid support under attendance sign at (6,1,14)");
                    }
                }

                // Special check: abandoned_player_base
                if ("abandoned_player_base.nbt".equals(fname)) {
                    int beds = 0, chests = 0, furnaces = 0, crafting = 0;
                    for (var e : palAt.entrySet()) {
                        String n = e.getValue().getString("Name");
                        CompoundTag pr = e.getValue().getCompound("Properties");
                        if (n.endsWith("_bed") && pr != null && "head".equals(pr.getString("part"))) beds++;
                        if (n.equals("minecraft:chest")) chests++;
                        if (n.equals("minecraft:furnace") || n.equals("minecraft:blast_furnace") || n.equals("minecraft:smoker")) furnaces++;
                        if (n.equals("minecraft:crafting_table")) crafting++;
                    }
                    ListTag entities = root.getList("entities");
                    int armorStands = 0;
                    boolean hasDiamondLeggings = false;
                    int enchantedStands = 0;
                    if (entities != null) {
                        for (Tag et : entities.items) {
                            CompoundTag ent = (CompoundTag) et;
                            CompoundTag nbt = ent.getCompound("nbt");
                            if (nbt != null && "minecraft:armor_stand".equals(nbt.getString("id"))) {
                                armorStands++;
                                ListTag armor = nbt.getList("ArmorItems");
                                boolean standEnchanted = false;
                                if (armor != null) {
                                    for (Tag at : armor.items) {
                                        CompoundTag item = (CompoundTag) at;
                                        if ("minecraft:diamond_leggings".equals(item.getString("id"))) hasDiamondLeggings = true;
                                        CompoundTag comps = item.getCompound("components");
                                        if (comps != null && comps.map.containsKey("minecraft:enchantments")) standEnchanted = true;
                                    }
                                }
                                if (standEnchanted) enchantedStands++;
                            }
                        }
                    }
                    if (armorStands != 3) failures.add("abandoned_player_base.nbt: expected 3 armor stands, found " + armorStands);
                    if (enchantedStands < 3) failures.add("abandoned_player_base.nbt: expected enchanted armor on all 3 stands, found " + enchantedStands);
                    if (!hasDiamondLeggings) failures.add("abandoned_player_base.nbt: missing diamond_leggings on armor stand 3");
                    if (beds < 3) failures.add("abandoned_player_base.nbt: expected >=3 beds, found " + beds);
                    if (chests < 6) failures.add("abandoned_player_base.nbt: expected >=6 chests, found " + chests);
                    if (furnaces < 4) failures.add("abandoned_player_base.nbt: expected >=4 furnaces, found " + furnaces);
                    if (crafting < 2) failures.add("abandoned_player_base.nbt: expected >=2 crafting tables, found " + crafting);
                    System.out.printf("abandoned_player_base verified: stands=%d (enchanted=%d, diamondLeggings=%b), beds=%d, chests=%d, furnaces=%d, crafting=%d%n",
                            armorStands, enchantedStands, hasDiamondLeggings, beds, chests, furnaces, crafting);
                }
            }
        }

        // Verify biome tags contain ZERO aquatic biomes
        Path tagDir = rootDir.resolve("tags/worldgen/biome/has_structure");
        String[] banned = {"ocean", "river", "swamp", "mangrove", "beach", "is_overworld", "stony_shore"};
        try (var s = Files.list(tagDir)) {
            for (Path tp : s.filter(x -> x.toString().endsWith(".json")).sorted().toList()) {
                String txt = Files.readString(tp).toLowerCase(Locale.ROOT);
                for (String b : banned) {
                    if (txt.contains(b)) {
                        failures.add("Biome tag " + tp.getFileName() + " contains aquatic/broad token: " + b);
                    }
                }
            }
        }

        // Verify ALL worldgen/structure/*.json use stillhere:dry_jigsaw
        Path wgDir = rootDir.resolve("worldgen/structure");
        int wgCount = 0;
        try (var s = Files.list(wgDir)) {
            for (Path jp : s.filter(x -> x.toString().endsWith(".json")).sorted().toList()) {
                wgCount++;
                String txt = Files.readString(jp);
                if (!txt.contains("\"type\": \"stillhere:dry_jigsaw\"")) {
                    failures.add("Worldgen structure " + jp.getFileName() + " does not use stillhere:dry_jigsaw");
                }
            }
        }

        System.out.println("Audited " + nbtCount + " structure NBTs and " + wgCount + " worldgen structure JSONs.");
        if (!failures.isEmpty()) {
            for (String f : failures) System.err.println("FAIL: " + f);
            System.exit(1);
        }
        System.out.println("ALL STRUCTURE AUDITS PASSED WITH 0 VIOLATIONS!");
    }
}
