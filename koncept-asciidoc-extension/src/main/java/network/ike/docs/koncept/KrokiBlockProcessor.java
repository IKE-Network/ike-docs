/*
 * Copyright © 2026 IKE Network (support@ike.network)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.koncept;

import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.extension.BlockProcessor;
import org.asciidoctor.extension.Reader;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A diagram block drawn by a Kroki server, in Java, where the {@code asciidoctor-diagram} gem
 * drew it under JRuby before (IKE-Network/ike-issues#1442).
 *
 * <p>The block's text goes to the server that {@code diagram-server-url} names, and the
 * drawing comes back as SVG. It is written to a file in the images folder, and the block
 * becomes an image block on that file, as the gem made it:
 * <ul>
 *   <li>the block's attributes carry over, its id and role among them, and a titled diagram
 *       is a numbered figure;</li>
 *   <li>the first two positional attributes name the file and the format, as in
 *       {@code [plantuml, five-channel-architecture, svg]}; a block that names no file gets a
 *       name from its text;</li>
 *   <li>with {@code diagram-svg-type=inline}, the image block names the file by its full path
 *       and asks for it inline, so the html5 backend writes the SVG into the page;</li>
 *   <li>on the html family the image block carries the drawing's width and height in pixels,
 *       unless the block gives its own;</li>
 *   <li>a drawing the server cannot make is logged as an error, and the block becomes a
 *       listing that says so above the diagram's text.</li>
 * </ul>
 *
 * <p>New with the move: drawings are kept in a cache folder, named by a hash of the server, the
 * type, the format and the text, so a rebuild does not ask the server again for a diagram that
 * has not changed. The folder is {@code diagram-cachedir} where that is set, otherwise
 * {@code .asciidoctor/diagram} in the output folder, where the gem kept its own.
 *
 * <p>A setting is read from the block first, then from the document as
 * {@code <type>-<setting>}, then as {@code diagram-<setting>}, as the gem read it.
 */
public abstract class KrokiBlockProcessor extends BlockProcessor {

    private static final Logger LOG = LoggerFactory.getLogger(KrokiBlockProcessor.class);

    private static final Pattern SCALE = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)");

    /** Creates the processor; AsciidoctorJ creates one for each registration. */
    protected KrokiBlockProcessor() {
    }

    /**
     * The diagram type, as Kroki names it in the request path.
     *
     * @return the type, such as {@code plantuml}
     */
    protected abstract String diagramType();

    /**
     * The text the server is sent for the block's text.
     *
     * @param code the block's text
     * @return the text to send; the block's text unless the type asks for more
     */
    protected String codeForServer(String code) {
        return code;
    }

    @Override
    public Object process(StructuralNode parent, Reader reader, Map<String, Object> attributes) {
        Cursor cursor = cursor(reader);
        String code = String.join("\n", reader.readLines());
        try {
            return image(parent, code, lowercased(attributes));
        } catch (IOException | RuntimeException e) {
            String text = "Failed to generate image: " + e.getMessage();
            log(new LogRecord(Severity.ERROR, cursor, text));
            return createBlock(parent, "listing", text + "\n" + code, new HashMap<>(attributes));
        }
    }

    private Object image(StructuralNode parent, String code, Map<String, Object> attrs) throws IOException {
        Document doc = parent.getDocument();
        Object formatAttribute = attrs.remove("format");
        String format = formatAttribute != null ? formatAttribute.toString() : setting(doc, attrs, "format", "svg");
        if (!"svg".equals(format)) {
            throw new IllegalArgumentException(diagramType() + " diagrams are drawn as svg, not " + format);
        }
        String serverType = setting(doc, attrs, "server-type", "kroki_io");
        if (!"kroki_io".equals(serverType)) {
            throw new IllegalArgumentException("only a Kroki server can draw diagrams, not " + serverType);
        }
        String server = setting(doc, attrs, "server-url", null);
        if (server == null || server.isBlank()) {
            throw new IllegalArgumentException("no Kroki server: set diagram-server-url");
        }

        DiagramSvg svg = drawing(doc, attrs, server, format, codeForServer(code));
        Object target = attrs.get("target");
        String imageName = (target != null ? target.toString() : "diag-" + diagramType() + "-" + hash(code, 32))
                + "." + format;
        Path imageFile = imageDir(doc).resolve(imageName).normalize();
        writeIfChanged(imageFile, svg.text());

        if (doc.getAttribute("backend", "html5").toString().toLowerCase(Locale.ROOT).contains("html")) {
            double scale = scale(attrs.remove("scale"));
            if (svg.width() != null && !attrs.containsKey("width")) {
                attrs.put("width", String.valueOf(DiagramSvg.wholePixels(svg.width(), scale)));
            }
            if (svg.height() != null && !attrs.containsKey("height")) {
                attrs.put("height", String.valueOf(DiagramSvg.wholePixels(svg.height(), scale)));
            }
        }

        Object alt = attrs.get("alt");
        String altText = alt != null ? alt.toString()
                : target != null ? altFromName(target.toString())
                : "Diagram";
        attrs.put("alt", specialCharacters(altText));

        Object scaledWidth = attrs.get("scaledwidth");
        if (scaledWidth != null) {
            String value = scaledWidth.toString();
            if (!value.isEmpty() && Character.isDigit(value.charAt(value.length() - 1))) {
                attrs.put("scaledwidth", value + "%");
            }
        }

        boolean fullPath = attrs.containsKey("data-uri") || doc.hasAttribute("data-uri");
        String svgType = attrs.containsKey("inline-option") ? "inline"
                : attrs.containsKey("interactive-option") ? "interactive"
                : setting(doc, attrs, "svg-type", null);
        if ("inline".equals(svgType)) {
            attrs.put("inline-option", "");
            fullPath = true;
        } else if ("interactive".equals(svgType)) {
            attrs.put("interactive-option", "");
        } else if (svgType != null && !"static".equals(svgType)) {
            throw new IllegalArgumentException("Unsupported SVG type: " + svgType);
        }
        attrs.put("target", fullPath ? imageFile.toString() : imageName);

        Object title = attrs.remove("title");
        Object caption = attrs.remove("caption");
        Block image = createBlock(parent, "image", "", attrs);
        if (title != null) {
            image.setTitle(title.toString());
            image.setCaption(figureCaption(doc, caption));
        }
        return image;
    }

    /**
     * The caption of a titled figure, as Asciidoctor assigns it to the image blocks it makes
     * itself: the block's own caption, else the document's {@code caption}, else
     * {@code figure-caption} with the next figure number. The parser does not assign one to an
     * image block an extension returns, so the gem assigned it, and so does this processor.
     */
    private static String figureCaption(Document doc, Object caption) {
        if (caption != null) {
            return caption.toString();
        }
        Object documentCaption = doc.getAttribute("caption");
        if (documentCaption != null) {
            return documentCaption.toString();
        }
        Object prefix = doc.getAttribute("figure-caption");
        if (prefix == null) {
            return null;
        }
        return prefix + " " + doc.getAndIncrementCounter("figure-number") + ". ";
    }

    /** The drawing from the cache, or from the server, kept in the cache for the next build. */
    private DiagramSvg drawing(Document doc, Map<String, Object> attrs, String server, String format,
                               String code) throws IOException {
        Path cacheDir = cacheDir(doc, attrs);
        Path cached = cacheDir.resolve(diagramType() + "-"
                + hash(server + "\n" + diagramType() + "\n" + format + "\n" + code, 64) + "." + format);
        if (Files.isRegularFile(cached)) {
            LOG.debug("{} drawing from the cache: {}", diagramType(), cached);
            return DiagramSvg.of(Files.readString(cached, StandardCharsets.UTF_8));
        }
        DiagramSvg svg = DiagramSvg.of(KrokiClient.draw(server, diagramType(), format, code));
        writeIfChanged(cached, svg.text());
        LOG.debug("{} drawing from {}, kept in {}", diagramType(), server, cached);
        return svg;
    }

    /** A setting from the block, then {@code <type>-<name>}, then {@code diagram-<name>} in the document. */
    private String setting(Document doc, Map<String, Object> attrs, String name, String fallback) {
        Object value = attrs.get(name);
        if (value == null) {
            value = doc.getAttribute(diagramType() + "-" + name);
        }
        if (value == null) {
            value = doc.getAttribute("diagram-" + name);
        }
        return value != null ? value.toString() : fallback;
    }

    private Path cacheDir(Document doc, Map<String, Object> attrs) {
        String cacheDir = setting(doc, attrs, "cachedir", null);
        if (cacheDir != null && !cacheDir.isBlank()) {
            return baseDir(doc).resolve(cacheDir).normalize();
        }
        return outputDir(doc).resolve(".asciidoctor").resolve("diagram");
    }

    /** {@code imagesoutdir} where set, otherwise {@code imagesdir} in the output folder. */
    static Path imageDir(Document doc) {
        Object imagesOutDir = doc.getAttribute("imagesoutdir");
        if (imagesOutDir != null && !imagesOutDir.toString().isBlank()) {
            return baseDir(doc).resolve(imagesOutDir.toString()).normalize();
        }
        Path out = outputDir(doc);
        Object imagesDir = doc.getAttribute("imagesdir");
        if (imagesDir == null || imagesDir.toString().isBlank()) {
            return out;
        }
        return out.resolve(imagesDir.toString()).normalize();
    }

    /** {@code outdir} where set, otherwise the {@code to_dir} option, otherwise the base folder. */
    static Path outputDir(Document doc) {
        Path base = baseDir(doc);
        Object outDir = doc.getAttribute("outdir");
        if (outDir != null && !outDir.toString().isBlank()) {
            return base.resolve(outDir.toString()).normalize();
        }
        Object toDir = doc.getOptions().get("to_dir");
        if (toDir != null && !toDir.toString().isBlank()) {
            return base.resolve(toDir.toString()).normalize();
        }
        return base;
    }

    /** The {@code base_dir} option, otherwise {@code docdir}, otherwise the working folder. */
    static Path baseDir(Document doc) {
        Object baseDir = doc.getOptions().get("base_dir");
        if (baseDir == null || baseDir.toString().isBlank()) {
            baseDir = doc.getAttribute("docdir");
        }
        if (baseDir == null || baseDir.toString().isBlank()) {
            return Path.of("").toAbsolutePath();
        }
        return Path.of(baseDir.toString()).toAbsolutePath().normalize();
    }

    /** Writes the text unless the file has it already, through a temporary file so a reader never sees half. */
    private static void writeIfChanged(Path file, String text) throws IOException {
        if (Files.isRegularFile(file) && Files.readString(file, StandardCharsets.UTF_8).equals(text)) {
            return;
        }
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), file.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temporary, text, StandardCharsets.UTF_8);
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Map<String, Object> lowercased(Map<String, Object> attributes) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) attributes).entrySet()) {
            if (entry.getKey() instanceof String key) {
                copy.put(key.toLowerCase(Locale.ROOT), entry.getValue());
            }
        }
        return copy;
    }

    private static double scale(Object scale) {
        if (scale != null) {
            Matcher m = SCALE.matcher(scale.toString());
            if (m.find()) {
                return Double.parseDouble(m.group(1));
            }
        }
        return 1.0;
    }

    /** The file name without its extension, underscores and hyphens read as spaces. */
    private static String altFromName(String target) {
        String name = Path.of(target).getFileName().toString();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name.replace('_', ' ').replace('-', ' ');
    }

    private static String specialCharacters(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String hash(String text, int length) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, length);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is part of every Java runtime", e);
        }
    }

    private static Cursor cursor(Reader reader) {
        int line = reader.getLineNumber();
        String file = reader.getFile();
        String dir = reader.getDir();
        return new Cursor() {
            @Override
            public int getLineNumber() {
                return line;
            }

            @Override
            public String getPath() {
                return file == null ? null : Path.of(file).getFileName().toString();
            }

            @Override
            public String getDir() {
                return dir;
            }

            @Override
            public String getFile() {
                return file;
            }
        };
    }
}
