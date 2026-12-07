package com.upbunify.util;

import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TextFormatterUtil {

    private static final Pattern BOLD = Pattern.compile("/b\\{(.*?)\\}");
    private static final Pattern ITALIC = Pattern.compile("/i\\{(.*?)\\}");
    private static final Pattern MONO = Pattern.compile("/m\\{(.*?)\\}");
    private static final Pattern STRIKE = Pattern.compile("/s\\{(.*?)\\}");
    private static final Pattern UNDERLINE = Pattern.compile("/u\\{(.*?)\\}");
    private static final Pattern SPOILER = Pattern.compile("/spoiler\\{(.*?)\\}");

    /**
     * Formatarea poate lungi textul (tăiat/subliniat adaugă un semn după fiecare literă), deci
     * limita coloanei se verifică pe rezultat. VARCHAR din Postgres numără caractere (code points).
     */
    public static void requireMaxLength(String text, int maxLength, String field) {
        if (text != null && text.codePointCount(0, text.length()) > maxLength) {
            throw new IllegalArgumentException(
                    field + " must not exceed " + maxLength + " characters after formatting");
        }
    }

    public static String formatText(String text) {
        if (text == null || text.trim().isEmpty()) {
            return text;
        }

        text = applyRegex(text, BOLD, TextFormatterUtil::toBoldUnicode);
        text = applyRegex(text, ITALIC, TextFormatterUtil::toItalicUnicode);
        text = applyRegex(text, MONO, TextFormatterUtil::toMonospaceUnicode);
        text = applyRegex(text, STRIKE, TextFormatterUtil::toStrikethrough);
        text = applyRegex(text, UNDERLINE, TextFormatterUtil::toUnderline);
        text = applyRegex(text, SPOILER, inner -> "[SPOILER: " + toUpsideDown(inner) + "]");
        return text;
    }

    private static String applyRegex(String text, Pattern pattern, UnaryOperator<String> style) {
        return pattern.matcher(text).replaceAll(match -> Matcher.quoteReplacement(style.apply(match.group(1))));
    }

    private static String toBoldUnicode(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                sb.appendCodePoint(0x1D400 + (c - 'A'));
            } else if (c >= 'a' && c <= 'z') {
                sb.appendCodePoint(0x1D41A + (c - 'a'));
            } else if (c >= '0' && c <= '9') {
                sb.appendCodePoint(0x1D7CE + (c - '0'));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String toItalicUnicode(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                sb.appendCodePoint(0x1D434 + (c - 'A'));
            } else if (c >= 'a' && c <= 'z') {
                sb.appendCodePoint(0x1D44E + (c - 'a'));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String toMonospaceUnicode(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                sb.appendCodePoint(0x1D670 + (c - 'A'));
            } else if (c >= 'a' && c <= 'z') {
                sb.appendCodePoint(0x1D68A + (c - 'a'));
            } else if (c >= '0' && c <= '9') {
                sb.appendCodePoint(0x1D7F6 + (c - '0'));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String toStrikethrough(String text) {
        return withMarkAfterEach(text, '\u0336');
    }

    private static String toUnderline(String text) {
        return withMarkAfterEach(text, '\u0332');
    }

    // Pe code point, nu pe char: un emoji sau o literă îngroșată ocupă două char-uri, iar semnul pus între ele
    // le strică pe amândouă (în baza de date ajung „??”).
    private static String withMarkAfterEach(String text, char mark) {
        StringBuilder sb = new StringBuilder();
        text.codePoints().forEach(codePoint -> sb.appendCodePoint(codePoint).append(mark));
        return sb.toString();
    }

    private static String toUpsideDown(String text) {
        String normal = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?.,";
        String upside  = "ɐqɔpǝɟƃɥᴉɾʞlɯuodbɹsʇnʌʍxʎz∀qƆpƎℲפHIſʞ˥WNOԀQᴚS┴∩ΛMX⅄Z0ƖᄅƐㄣϛ9ㄥ86¡¿'˙";

        StringBuilder sb = new StringBuilder();
        // reverse() păstrează perechile de char-uri (emoji, litere îngroșate) în ordinea lor.
        for (char c : new StringBuilder(text).reverse().toString().toCharArray()) {
            int index = normal.indexOf(c);
            sb.append(index == -1 ? c : upside.charAt(index));
        }
        return sb.toString();
    }
}