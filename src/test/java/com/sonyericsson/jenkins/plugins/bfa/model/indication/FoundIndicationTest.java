package com.sonyericsson.jenkins.plugins.bfa.model.indication;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class FoundIndicationTest {

    @Test
    void invalidXmlCharactersAreRemovedFromMatchingString() {
        FoundIndication indication = new FoundIndication(
                ".*FAILED.*", "log", "FAILED \u001b[31mStep failed\u001b[0m", 1);

        assertEquals("FAILED [31mStep failed[0m", indication.getMatchingString());
    }

    @Test
    void validCharactersAreKept() {
        String text = "tab\there, unicode \u00e9\u4e2d, emoji \uD83D\uDE00";
        FoundIndication indication = new FoundIndication(".*", "log", text, 1);

        assertEquals(text, indication.getMatchingString());
    }

    @Test
    void invalidXmlCharactersAreRemovedWhenConvertingFromLineNumber() {
        FoundIndication indication = new FoundIndication(".*", "log", null, 1);

        indication.convertFromLineNumber(List.of("bad\u001bline"));

        assertEquals("badline", indication.getMatchingString());
    }
}
