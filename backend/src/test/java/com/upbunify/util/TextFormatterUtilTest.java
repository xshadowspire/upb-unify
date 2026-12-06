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
}
