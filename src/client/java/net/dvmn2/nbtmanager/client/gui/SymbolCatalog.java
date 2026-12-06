package net.dvmn2.nbtmanager.client.gui;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * The printable Unicode code points of the running JVM, grouped by Unicode block, with their lower-case names for
 * searching. Built once on a worker thread on first use and then shared; the result is immutable.
 */
final class SymbolCatalog {

    /**
     * A Unicode block.
     *
     * @param label      the readable block name
     * @param codePoints the printable code points of the block in ascending order; never modified
     */
    record Block(String label, int[] codePoints) {
    }

    /**
     * A code point with its name.
     *
     * @param codePoint the code point
     * @param name      the lower-case Unicode name
     */
    record Named(int codePoint, String name) {
    }

    /**
     * The whole catalog.
     *
     * @param blocks the non-empty blocks in code point order
     * @param named  every searchable code point in ascending order
     */
    record Catalog(List<Block> blocks, List<Named> named) {
    }

    private static final int MAX_CODE_POINT = Character.MAX_CODE_POINT;
    /** Names of these code points are generated from the code, so searching them by name is pointless. */
    private static final String IDEOGRAPH_MARK = "IDEOGRAPH";
    private static final String HANGUL_PREFIX = "HANGUL SYLLABLE";

    private static final Logger LOGGER = LoggerFactory.getLogger("nbtmanager");

    private static CompletableFuture<Catalog> future;

    private SymbolCatalog() {
    }

    /**
     * Starts building the catalog if that has not happened yet and returns the shared future. A build that failed is
     * forgotten, so the next call tries again.
     */
    static synchronized CompletableFuture<Catalog> load() {
        if (future == null) {
            CompletableFuture<Catalog> started = CompletableFuture.supplyAsync(SymbolCatalog::build);
            started.whenComplete((catalog, failure) -> {
                if (failure != null) {
                    forget(started, failure);
                }
            });
            future = started;
        }
        return future;
    }

    private static synchronized void forget(CompletableFuture<Catalog> failed, Throwable failure) {
        LOGGER.warn("Could not build the symbol catalog", failure);
        if (future == failed) {
            future = null;
        }
    }

    /** Returns the code point as a string. */
    static String text(int codePoint) {
        return new String(Character.toChars(codePoint));
    }

    private static Catalog build() {
        int[] all = new int[MAX_CODE_POINT + 1];
        int count = 0;
        int blockStart = 0;
        Character.UnicodeBlock current = null;
        List<Block> blocks = new ArrayList<>();
        List<Named> named = new ArrayList<>();
        for (int codePoint = 0; codePoint <= MAX_CODE_POINT; codePoint++) {
            if (!isPrintable(codePoint)) {
                continue;
            }
            Character.UnicodeBlock block = Character.UnicodeBlock.of(codePoint);
            if (block != current) {
                addBlock(blocks, current, all, blockStart, count);
                current = block;
                blockStart = count;
            }
            all[count++] = codePoint;
            String name = Character.getName(codePoint);
            if (name != null && !name.contains(IDEOGRAPH_MARK) && !name.startsWith(HANGUL_PREFIX)) {
                named.add(new Named(codePoint, name.toLowerCase(Locale.ROOT)));
            }
        }
        addBlock(blocks, current, all, blockStart, count);
        return new Catalog(List.copyOf(blocks), List.copyOf(named));
    }

    private static void addBlock(List<Block> blocks, Character.UnicodeBlock block, int[] all, int from, int to) {
        if (block != null && to > from) {
            blocks.add(new Block(label(block), Arrays.copyOfRange(all, from, to)));
        }
    }

    private static String label(Character.UnicodeBlock block) {
        StringBuilder label = new StringBuilder();
        for (String word : block.toString().toLowerCase(Locale.ROOT).split("_")) {
            if (label.length() > 0) {
                label.append(' ');
            }
            label.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return label.toString();
    }

    /** Excludes what has no visible glyph of its own: controls, format characters, line separators, unused. */
    private static boolean isPrintable(int codePoint) {
        return switch (Character.getType(codePoint)) {
            case Character.UNASSIGNED, Character.CONTROL, Character.FORMAT, Character.SURROGATE,
                    Character.PRIVATE_USE, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR -> false;
            default -> true;
        };
    }
}
