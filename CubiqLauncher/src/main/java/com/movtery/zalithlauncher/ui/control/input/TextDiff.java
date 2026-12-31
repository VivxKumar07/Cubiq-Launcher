package com.movtery.zalithlauncher.ui.control.input;

/**
 * Computes the minimal (backspaces, appendedText) edit between a previous slice and a new slice
 * so IME composing updates (e.g. "s" -> "st" -> "sti" -> "stick") never spam spurious backspaces
 * or duplicate characters in Minecraft chat.
 */
public final class TextDiff {
    public final int backspaces;
    public final String textToSend;

    public TextDiff(int backspaces, String textToSend) {
        this.backspaces = backspaces;
        this.textToSend = textToSend;
    }

    public static TextDiff compute(CharSequence before, CharSequence after) {
        int beforeLen = before == null ? 0 : before.length();
        int afterLen = after == null ? 0 : after.length();
        int minLen = Math.min(beforeLen, afterLen);
        int common = 0;
        while (common < minLen && before.charAt(common) == after.charAt(common)) {
            common++;
        }
        // Avoid splitting a surrogate pair across the common prefix boundary.
        if (common > 0 && common < minLen && Character.isHighSurrogate(before.charAt(common - 1))) {
            common--;
        }
        int backspaces = 0;
        for (int i = common; i < beforeLen; ) {
            int cp = Character.codePointAt(before, i);
            backspaces++;
            i += Character.charCount(cp);
        }
        String appended = common < afterLen ? after.subSequence(common, afterLen).toString() : "";
        return new TextDiff(backspaces, appended);
    }
}
