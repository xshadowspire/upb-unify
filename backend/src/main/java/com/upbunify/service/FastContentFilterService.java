package com.upbunify.service;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FastContentFilterService {

    private static final String[] BLACKLIST = {

            // Fără "spam", "hack", "anal", "penis", "retard": apar în teme, cursuri și în franceză (ILS),
            // iar filtrul rescrie textul definitiv, înainte de salvare.
            "prost",
            "proasta", "pula", "pule", "pulii", "pizda", "pizde", "coaie", "coi",
            "muie", "muist", "futut", "futa", "futere", "sloboz", "cacat", "rahat",
            "jeg", "jegos", "curva", "curve", "bulangiu", "handicapat",

            "fuck", "fucking", "fucked", "fucker", "motherfucker", "bitch", "bitches",
            "ass", "asshole", "dick", "dicks", "pussy", "cunt",
            "cock", "cocksucker", "bastard", "slut", "whore", "wanker"
    };

    private Pattern forbiddenWordPattern;

    @PostConstruct
    void init() {
        String joined = String.join("|", BLACKLIST);
        // Nu \b: acela ține „_” drept literă, iar un cuvânt interzis urmat de „_x” trecea în numele de comunitate.
        forbiddenWordPattern = Pattern.compile("(?<![A-Za-z0-9])(" + joined + ")(?![A-Za-z0-9])", Pattern.CASE_INSENSITIVE);
    }

    public String sanitize(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        Matcher matcher = forbiddenWordPattern.matcher(input);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(sb, "*".repeat(matcher.group().length()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
