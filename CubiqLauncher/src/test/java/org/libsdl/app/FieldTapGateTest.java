package org.libsdl.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class FieldTapGateTest {
    private final FieldTapGate gate = new FieldTapGate();

    @Test public void openingMenuOutsideEditorDoesNotActivateIt() {
        assertFalse(gate.consume(10, 20, 100, 30, 100));
        gate.record(50, 80, 100);
        assertFalse(gate.consume(10, 20, 100, 30, 110));
    }

    @Test public void tapCanWaitForBoundsButCannotBeReused() {
        gate.record(10, 20, 100);
        assertFalse(gate.consume(0, 0, 1, 1, 105));
        assertTrue(gate.consume(10, 20, 100, 30, 120));
        assertFalse(gate.consume(10, 20, 100, 30, 121));
    }

    @Test public void staleAndCancelledTapsAreIgnored() {
        gate.record(40, 30, 100);
        assertFalse(gate.consume(10, 20, 100, 30, 501));
        gate.record(40, 30, 600);
        gate.clear();
        assertFalse(gate.consume(10, 20, 100, 30, 601));
    }

    @Test public void secondTapOnSameEditorAfterBackIsAccepted() {
        gate.record(40, 30, 100);
        assertTrue(gate.consume(10, 20, 100, 30, 120));
        gate.clear();
        gate.record(40, 30, 800);
        assertTrue(gate.consume(10, 20, 100, 30, 810));
    }

    @Test public void placeholderSearchAndChatAvoidInventoryGrid() {
        assertTrue(FieldTapGate.inTextBand(.5f, .09f));
        assertTrue(FieldTapGate.inTextBand(.58f, .25f));
        assertTrue(FieldTapGate.inTextBand(.2f, .95f));
        assertFalse(FieldTapGate.inTextBand(.5f, .5f));
        assertFalse(FieldTapGate.inTextBand(.91f, .2f));
    }

    @Test public void rightAndBottomEdgesAreExclusive() {
        gate.record(110, 30, 100);
        assertFalse(gate.consume(10, 20, 100, 30, 101));
        gate.record(40, 50, 110);
        assertFalse(gate.consume(10, 20, 100, 30, 111));
    }
}
