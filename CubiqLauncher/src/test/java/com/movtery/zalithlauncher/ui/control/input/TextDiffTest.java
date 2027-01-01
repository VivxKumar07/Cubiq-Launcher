package com.movtery.zalithlauncher.ui.control.input;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TextDiffTest {
    @Test
    public void composingAppendEmitsOnlyNewCharacters() {
        TextDiff d1 = TextDiff.compute("", "s");
        assertEquals(0, d1.backspaces);
        assertEquals("s", d1.textToSend);

        TextDiff d2 = TextDiff.compute("s", "st");
        assertEquals(0, d2.backspaces);
        assertEquals("t", d2.textToSend);

        TextDiff d3 = TextDiff.compute("st", "sti");
        assertEquals(0, d3.backspaces);
        assertEquals("i", d3.textToSend);

        TextDiff d4 = TextDiff.compute("sti", "stick");
        assertEquals(0, d4.backspaces);
        assertEquals("ck", d4.textToSend);
    }

    @Test
    public void autocorrectEmitsMinimalBackspacesAndSuffix() {
        TextDiff d = TextDiff.compute("stik", "stick");
        assertEquals(1, d.backspaces);
        assertEquals("ck", d.textToSend);
    }

    @Test
    public void deletionEmitsOnlyRemovedCodePoints() {
        TextDiff d = TextDiff.compute("stick", "sti");
        assertEquals(2, d.backspaces);
        assertEquals("", d.textToSend);
    }

    @Test
    public void unchangedTextEmitsNothing() {
        TextDiff d = TextDiff.compute("stick", "stick");
        assertEquals(0, d.backspaces);
        assertEquals("", d.textToSend);
    }
}
