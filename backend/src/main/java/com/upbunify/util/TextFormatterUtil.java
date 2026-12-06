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
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            sb.append(c).append('\u0336');
        }
        return sb.toString();
    }

    private static String toUnderline(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            sb.append(c).append('\u0332');
        }
        return sb.toString();
    }

    private static String toUpsideDown(String text) {
        String normal = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?.,";
        String upside  = "ɐqɔpǝɟƃɥᴉɾʞlɯuodbɹsʇnʌʍxʎz∀qƆpƎℲפHIſʞ˥WNOԀQᴚS┴∩ΛMX⅄Z0ƖᄅƐㄣϛ9ㄥ86¡¿'˙";

        StringBuilder sb = new StringBuilder();
        for (int i = text.length() - 1; i >= 0; i--) {
            char c = text.charAt(i);
            int index = normal.indexOf(c);
            if (index != -1) {
                sb.append(upside.charAt(index));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}