package network.ike.docs.koncept;

import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The ike source highlighter, through Asciidoctor as a document build runs it. */
class IkeSourceHighlighterTest {

    private static final String DOCUMENT = """
            = Listings
            :source-highlighter: ike

            [source,java]
            ----
            public class A { } // <1>
            ----
            <1> The class.

            [source,xml]
            ----
            <a href="x">1 &lt; 2</a>
            ----

            [source,nginx]
            ----
            server { listen 80; }
            ----

            [source]
            ----
            a <b> & c // <1>
            ----
            <1> A callout in a block with no language.
            """;

    private static Asciidoctor asciidoctor;

    @BeforeAll
    static void start() {
        asciidoctor = Asciidoctor.Factory.create();
        IkeSourceHighlighter.register(asciidoctor);
    }

    @AfterAll
    static void stop() {
        asciidoctor.close();
    }

    private static String convert(String source, Attributes attributes) {
        return asciidoctor.convert(source, Options.builder()
                .safe(SafeMode.UNSAFE)
                .standalone(true)
                .attributes(attributes)
                .build());
    }

    @Test
    void colorsListingsAndPutsTheStylesheetInTheHead() {
        String html = convert(DOCUMENT, Attributes.builder().build());
        assertTrue(html.contains("<pre class=\"ike highlight\"><code data-lang=\"java\">"), html);
        assertTrue(html.contains("<span class=\"tk-keyword\">public</span>"), html);
        assertTrue(html.contains("<span class=\"tk-type\">A</span>"), html);
        assertTrue(html.contains("<b class=\"conum\">(1)</b>"), html);
        assertTrue(html.contains("<span class=\"tk-tag\">&lt;a</span>"), html);
        assertTrue(html.contains("<span class=\"tk-attribute-value\">&quot;x&quot;</span>")
                || html.contains("<span class=\"tk-attribute-value\">\"x\"</span>"), html);
        assertTrue(html.contains("<span class=\"tk-escape\">&amp;lt;</span>"), html);
        assertTrue(html.contains("<code data-lang=\"nginx\">server { listen 80; }</code>"), html);
        assertTrue(html.contains("<pre class=\"ike highlight\"><code>a &lt;b&gt; &amp; c // <b class=\"conum\">(1)</b></code></pre>"), html);
        int head = html.indexOf("</head>");
        int style = html.indexOf("pre.ike{background:#f7f7f8}");
        assertTrue(style > 0 && style < head, "the stylesheet is in the head");
        assertFalse(html.contains("CodeRay"), html);
    }

    @Test
    void aDocumentWithNoSourceBlockGetsNoStylesheet() {
        assertTrue(convert(DOCUMENT, Attributes.builder().build()).contains("pre.ike{background"));
        String html = convert("= Prose\n:source-highlighter: ike\n\nNo listings here.\n\n----\nplain listing\n----\n",
                Attributes.builder().build());
        assertFalse(html.contains("pre.ike{background"), html);
    }

    @Test
    void aSourceBlockWithNoLanguageStillGetsTheStylesheet() {
        String html = convert("= One\n:source-highlighter: ike\n\n[source]\n----\nplain\n----\n", Attributes.builder().build());
        assertTrue(html.contains("<pre class=\"ike highlight\"><code>plain</code></pre>"), html);
        assertTrue(html.contains("pre.ike{background"), html);
    }

    @Test
    void linksAndWritesTheStylesheetWhenTheDocumentLinksItsOwn(@TempDir Path folder) throws IOException {
        Path source = folder.resolve("listings.adoc");
        Files.writeString(source, DOCUMENT);
        asciidoctor.convertFile(source.toFile(), Options.builder()
                .safe(SafeMode.UNSAFE)
                .standalone(true)
                .toDir(folder.toFile())
                .mkDirs(true)
                .attributes(Attributes.builder().linkCss(true).copyCss(true).build())
                .build());
        String html = Files.readString(folder.resolve("listings.html"));
        assertTrue(html.contains("<link rel=\"stylesheet\" href=\"./" + IkeSourceHighlighter.STYLESHEET + "\"")
                || html.contains("<link rel=\"stylesheet\" href=\"" + IkeSourceHighlighter.STYLESHEET + "\""), html);
        assertFalse(html.contains("pre.ike{background"), "no inline stylesheet when linked");
        Path css = folder.resolve(IkeSourceHighlighter.STYLESHEET);
        assertTrue(Files.isRegularFile(css), "the stylesheet is written beside the document");
        assertTrue(Files.readString(css).contains("pre.ike .tk-keyword{"));
    }
}
