package com.careerradar.ingestion.jobicy;

import java.io.IOException;
import java.io.StringReader;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;

/** Extract only text nodes. No resource loading, attributes or executable markup. */
final class PlainText {
    static String extract(String html) {
        if (html == null || html.length() > 250_000) throw new IllegalArgumentException("INVALID_HTML");
        var out = new StringBuilder();
        try {
            new ParserDelegator().parse(new StringReader(html), new HTMLEditorKit.ParserCallback() {
                private int hidden;
                public void handleStartTag(HTML.Tag tag, MutableAttributeSet attrs, int pos) {
                    if (tag == HTML.Tag.SCRIPT || tag == HTML.Tag.STYLE) hidden++;
                }
                public void handleEndTag(HTML.Tag tag, int pos) {
                    if ((tag == HTML.Tag.SCRIPT || tag == HTML.Tag.STYLE) && hidden > 0) hidden--;
                }
                public void handleText(char[] data, int pos) {
                    if (hidden == 0) out.append(data).append(' ');
                }
            }, true);
        } catch (IOException e) {
            throw new IllegalArgumentException("INVALID_HTML", e);
        }
        return out.toString().replace('<', '‹').replace('>', '›').replaceAll("(?U)\\s+", " ").strip();
    }
}
