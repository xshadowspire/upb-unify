package com.upbunify.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TextFormatterUtilTest {

    @Test
    void formatsMarkersAndKeepsDollarSignsInsideThem() {
        // $ e special în înlocuirile regex; fără quoteReplacement, "$5" ar arunca "No group 5".
        assertEquals("$𝟓 a̶ [SPOILER: ¡ᴉɥ]",
                TextFormatterUtil.formatText("/b{$5} /s{a} /spoiler{hi!}"));
    }

    // Un emoji sau o literă îngroșată ocupă două char-uri; despărțite, ajungeau în baza de date ca „??”.
    @Test
    void keepsEmojiAndBoldLettersWholeInsideOtherStyles() {
        String emoji = Character.toString(0x1F62D);
        assertEquals(emoji + Character.toString(0x336), TextFormatterUtil.formatText("/s{" + emoji + "}"));
        assertEquals(emoji + Character.toString(0x332), TextFormatterUtil.formatText("/u{" + emoji + "}"));
        assertEquals("[SPOILER: " + Character.toString(0x1D422) + Character.toString(0x1D421) + "]",
                TextFormatterUtil.formatText("/spoiler{/b{hi}}"));
    }
}
