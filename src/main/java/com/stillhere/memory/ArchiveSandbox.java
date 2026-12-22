package com.stillhere.memory;

import com.stillhere.StillHereMod;
import com.stillhere.core.StillHereConfig;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Strictly sandboxed external ARG file writer.
 * Every read/write is canonicalized and verified to remain inside <game_dir>/stillhere_archive/.
 * Never touches Desktop, user profile, OS files, registry, or anything outside the game directory.
 */
public final class ArchiveSandbox {
    public static final String ARCHIVE_DIR_NAME = "stillhere_archive";
    public static final String CLOSURE_PHRASE = "you can rest now";

    private ArchiveSandbox() {
    }

    public static Path getArchiveRoot() {
        return FMLPaths.GAMEDIR.get().resolve(ARCHIVE_DIR_NAME).toAbsolutePath().normalize();
    }

    public static Path resolveSafe(String relativeFileName) {
        if (relativeFileName == null || relativeFileName.isBlank()
                || relativeFileName.contains("..")
                || relativeFileName.contains("/")
                || relativeFileName.contains("\\")) {
            throw new SecurityException("Blocked unsafe stillhere_archive path: " + relativeFileName);
        }
        Path root = getArchiveRoot();
        Path resolved = root.resolve(relativeFileName).toAbsolutePath().normalize();
        if (!resolved.startsWith(root) || resolved.equals(root)) {
            throw new SecurityException("Path escapes stillhere_archive sandbox: " + resolved);
        }
        return resolved;
    }

    public static boolean writeTextFile(String fileName, String content) {
        if (!StillHereConfig.isArchiveOutputEnabled()) {
            return false;
        }
        try {
            Path root = getArchiveRoot();
            Files.createDirectories(root);
            Path target = resolveSafe(fileName);
            Files.writeString(target, content, StandardCharsets.UTF_8);
            return true;
        } catch (IOException | SecurityException e) {
            StillHereMod.LOGGER.warn("ArchiveSandbox failed to write {}: {}", fileName, e.getMessage());
            return false;
        }
    }

    public static boolean writeBytes(String fileName, byte[] bytes) {
        if (!StillHereConfig.isArchiveOutputEnabled()) {
            return false;
        }
        try {
            Path root = getArchiveRoot();
            Files.createDirectories(root);
            Path target = resolveSafe(fileName);
            Files.write(target, bytes);
            return true;
        } catch (IOException | SecurityException e) {
            StillHereMod.LOGGER.warn("ArchiveSandbox failed to write binary {}: {}", fileName, e.getMessage());
            return false;
        }
    }

    public static int clearSandbox() {
        Path root = getArchiveRoot();
        if (!Files.exists(root)) return 0;
        int removed = 0;
        try (var stream = Files.list(root)) {
            for (Path p : stream.toList()) {
                Path normalized = p.toAbsolutePath().normalize();
                if (normalized.startsWith(root) && Files.isRegularFile(normalized)) {
                    Files.deleteIfExists(normalized);
                    removed++;
                }
            }
        } catch (IOException e) {
            StillHereMod.LOGGER.warn("ArchiveSandbox failed to clear: {}", e.getMessage());
        }
        return removed;
    }

    public static String caesarShift(String input, int shift) {
        StringBuilder sb = new StringBuilder(input.length());
        int normalized = ((shift % 26) + 26) % 26;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c >= 'a' && c <= 'z') {
                sb.append((char) ('a' + (c - 'a' + normalized) % 26));
            } else if (c >= 'A' && c <= 'Z') {
                sb.append((char) ('A' + (c - 'A' + normalized) % 26));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Drops the timeless Layer-3 ARG files into <game_dir>/stillhere_archive/.
     * forgotten_page.txt is Caesar-shifted by +3 so players decode it using the -3 hint from tape_04_sunday.ogg.
     */
    public static int dropLoreArchive(String playerName, int spawnX, int spawnZ) {
        if (!StillHereConfig.isArchiveOutputEnabled()) return 0;
        String safeName = StillHereConfig.isStreamerMode() ? "someone" : playerName;
        int count = 0;

        if (writeTextFile("last_night.txt", """
                ARCHIVE NOTE // THE LAST NORMAL NIGHT
                --------------------------------------------------
                Nobody argued. Nobody said goodbye.
                One of us logged off saying "brb" and left a torch half-placed on the roof corner.
                The furnaces kept burning until the coal ran out.
                The wolf stayed sitting by the oak door.
                
                the_host couldn't bring themselves to click Delete World.
                So they left a small wrapper running in the dark to keep the chunks warm.
                
                0 players online.
                0 players online.
                0 players online.
                """)) count++;

        if (writeTextFile("still_saved.txt", """
                WRAPPER LOG // stillhere
                --------------------------------------------------
                status: alive (waiting)
                active_listener: %s
                anchor_offset_hint: +412, +1024 from where you first stood (%d, %d)
                
                You left the door open when you walked away back then.
                I kept every block where you dropped it.
                Why did it take so long to come back?
                """.formatted(safeName, spawnX + 412, spawnZ + 1024))) count++;

        if (writeTextFile("before_we_left.txt", """
                FRAGMENT // BEFORE LIFE GOT LOUD
                --------------------------------------------------
                Remember that one quiet season when a crooked wooden house
                and a bridge stopping halfway across the water felt like enough?
                
                Someone came back for a single night, years later.
                They saw how stretched the hallway had grown and closed the window before dawn.
                That was the night I learned what the Escape key sounds like.
                
                Please don't close the window yet.
                """)) count++;

        String plaintext = """
                TO WHOEVER STILL LISTENS:
                
                I was never trying to hurt you. I only screamed because the dark gets so quiet when nobody is rendering the sky.
                
                If you want to let this world finally sleep, sign a Book and Quill to the_host with the words:
                %s
                
                Or extinguish every torch in the Starter House loop and walk calmly to the end of the dock.
                
                Thank you for staying a little longer.
                """.formatted(CLOSURE_PHRASE);

        String encoded = "CIPHER // SHIFT +3 (DECODE WITH THE NUMBER HIDDEN ON TAPE 04)\n"
                + "--------------------------------------------------\n"
                + caesarShift(plaintext, 3);
        if (writeTextFile("forgotten_page.txt", encoded)) count++;

        return count;
    }
}
