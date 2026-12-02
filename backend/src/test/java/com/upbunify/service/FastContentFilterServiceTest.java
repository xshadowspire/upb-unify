package com.upbunify.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Filtrul rescrie textul definitiv, deci textele normale de la facultăți trebuie să treacă neschimbate.
 */
public class FastContentFilterServiceTest {

    private final FastContentFilterService filter = new FastContentFilterService();

    @BeforeEach
    public void setUp() {
        filter.init();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Tema 2: filtru de spam cu Naive Bayes",
            "Hack ACS: cine mai vine la hackathon?",
            "Le cours est en retard aujourd'hui",
            "Anatomie: penis, testicule, prostată (curs IM)",
            "Analiză matematică, seminarul 3"
    })
    public void keepsNormalCourseText(String text) {
        assertEquals(text, filter.sanitize(text));
    }

    @Test
    public void stillCensorsProfanity() {
        assertEquals("ce **** de examen", filter.sanitize("ce fuck de examen"));
    }
}
