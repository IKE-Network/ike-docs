package network.ike.docs.plugin;

import network.ike.docs.koncept.GraphvizBlockProcessor;
import network.ike.docs.koncept.IkeSourceHighlighter;
import network.ike.docs.koncept.KonceptInlineMacro;
import network.ike.docs.koncept.KonceptTreeBlockProcessor;
import network.ike.docs.koncept.PlantUmlBlockProcessor;
import network.ike.docs.typst.asciidoc.TypstConverter;
import org.apache.maven.api.plugin.MojoException;
import org.apache.maven.api.plugin.annotations.Mojo;
import org.apache.maven.api.plugin.annotations.Parameter;
import org.apache.maven.api.plugin.Log;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Attributes;
import org.asciidoctor.AttributesBuilder;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.extension.ExtensionGroup;
import org.asciidoctor.extension.Postprocessor;
import org.asciidoctor.log.LogHandler;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Generate documentation from AsciiDoc sources using AsciidoctorJ.
 *
 * <p>Writes the outputs of ike-platform's {@code doc-pipeline} profile, one
 * conversion each, into the folders the profile's
 * {@code asciidoctor-maven-plugin} executions wrote, so every step after the
 * conversion reads what it read before (IKE-Network/ike-issues#1440):
 * {@code html}, {@code html-single},
 * {@code pdf-html-prince}, {@code pdf-html-ah}, {@code pdf-html-weasyprint},
 * {@code docbook-xep} and {@code docbook-fop}, each switched by the same
 * {@code ike.skip.*} property with the same default. The profile's PDF by
 * Prawn is retired (IKE-Network/ike-issues#1442). An eighth output,
 * {@code typst}, is this goal's own.
 *
 * <p>Each output converts the documents of the source directory (or the
 * source document alone, for {@code html-single}),
 * copies the source directory's other files beside them, and gets the
 * attributes {@link AsciidocAttributeSet} builds. The Koncept extensions
 * register through their service file, once for the whole run; the two
 * postprocessors, {@code KonceptGlossaryProcessor} and
 * {@code EmptyParagraphPostprocessor}, register in an extension group for
 * each output that runs them and leave with it, so no later output loses a
 * block extension.
 *
 * <p>The outputs are checked for unresolved attributes, missing includes,
 * broken cross-references and missing images; the findings are reported, and
 * fail the build only in strict mode.
 *
 * <p>A message an extension logs as fatal is such a finding too.
 * Asciidoctor itself logs none while it converts. The {@code [bpmn]}
 * block's link checks log them: a diagram that links to an anchor that
 * nothing has, or to a text with no cross reference back. It is a warning,
 * and fails the build only in strict mode (KEC, 2026-12-29,
 * IKE-Network/ike-issues#1520). Every output is still written first, so
 * the pages can be looked at.
 *
 * <p>Usage:
 * <pre>{@code
 * <execution>
 *     <id>generate-docs</id>
 *     <phase>prepare-package</phase>
 *     <goals><goal>asciidoc</goal></goals>
 *     <configuration>
 *         <sourceDocumentName>index.adoc</sourceDocumentName>
 *         <attributes>
 *             <icons>font</icons>
 *         </attributes>
 *     </configuration>
 * </execution>
 * }</pre>
 */
@Mojo(name = "asciidoc",
      defaultPhase = "generate-resources")
public class AsciidocMojo implements org.apache.maven.api.plugin.Mojo {

    @org.apache.maven.api.di.Inject
    private org.apache.maven.api.plugin.Log log;

    /**
     * Access the Maven logger.
     * @return the logger
     */
    protected org.apache.maven.api.plugin.Log getLog() { return log; }

    /** The project, for its properties: each becomes an attribute. */
    @org.apache.maven.api.di.Inject
    private org.apache.maven.api.Project project;

    /**
     * The session, for the project's live properties, which include those a
     * goal earlier in the build set, such as {@code adoc} and {@code topics}
     * from {@code ike:adoc-union}.
     */
    @org.apache.maven.api.di.Inject
    private org.apache.maven.api.Session session;

    // ── Source / output ───────────────────────────────────────────────

    /** AsciiDoc source directory. */
    @Parameter(property = "ike.asciidoc.sourceDirectory",
               defaultValue = "${project.basedir}/src/docs/asciidoc")
    File sourceDirectory;

    /**
     * Root output directory. Each output writes to its own folder below it,
     * as ike-platform's {@code asciidoc.output.directory} did.
     */
    @Parameter(property = "ike.asciidoc.outputDirectory",
               defaultValue = "${project.build.directory}/generated-docs")
    File outputDirectory;

    /**
     * Source document name (e.g., {@code index.adoc}). When set,
     * {@code html-single} converts this document alone,
     * and the other outputs every document. When not set, every output
     * converts every document.
     */
    @Parameter(property = "ike.asciidoc.sourceDocumentName")
    String sourceDocumentName;

    /** Base directory for relative includes. */
    @Parameter(property = "ike.asciidoc.baseDir",
               defaultValue = "${project.basedir}/src/docs/asciidoc")
    File baseDir;

    // ── Output switches (ike-platform's properties and defaults) ──────

    /** Skip all execution. */
    @Parameter(property = "ike.asciidoc.skip", defaultValue = "false")
    boolean skip;

    /** Skip the browser HTML, {@code html}. */
    @Parameter(property = "ike.skip.html", defaultValue = "false")
    boolean skipHtml;

    /** Skip the single-file HTML, {@code html-single}. */
    @Parameter(property = "ike.skip.html-single", defaultValue = "false")
    boolean skipHtmlSingle;

    /** Skip the print HTML for Prince, {@code pdf-html-prince}. */
    @Parameter(property = "ike.skip.prince", defaultValue = "false")
    boolean skipPrince;

    /** Skip the print HTML for Antenna House, {@code pdf-html-ah}. */
    @Parameter(property = "ike.skip.ah", defaultValue = "true")
    boolean skipAh;

    /** Skip the print HTML for WeasyPrint, {@code pdf-html-weasyprint}. */
    @Parameter(property = "ike.skip.weasyprint", defaultValue = "true")
    boolean skipWeasyprint;

    /** Skip the DocBook for XEP, {@code docbook-xep}. */
    @Parameter(property = "ike.skip.xep", defaultValue = "true")
    boolean skipXep;

    /** Skip the DocBook for FOP, {@code docbook-fop}. */
    @Parameter(property = "ike.skip.fop", defaultValue = "true")
    boolean skipFop;

    /**
     * Skip the Typst backend ({@code .typ} source for {@code typst compile}).
     * Off by default while the Typst print target is a spike
     * (IKE-Network/ike-issues#1307).
     */
    @Parameter(property = "ike.skip.typst", defaultValue = "true")
    boolean skipTypst;

    /**
     * The directory {@code typst compile --root} will be given: the converter
     * emits image paths relative to it so Typst can read files outside the
     * {@code .typ} file's own directory.
     */
    @Parameter(property = "ike.typst.root", defaultValue = "${basedir}")
    File typstRoot;

    // ── HTML options ──────────────────────────────────────────────────

    /** Table of contents placement of {@code html} and {@code html-single}. */
    @Parameter(property = "ike.asciidoc.htmlToc", defaultValue = "left")
    String htmlToc;

    /** Table of contents depth of every HTML output. */
    @Parameter(property = "ike.asciidoc.htmlTocLevels", defaultValue = "3")
    int htmlTocLevels;

    // ── Diagram / shared resources ────────────────────────────────────

    /** Kroki diagram server URL. */
    @Parameter(property = "ike.asciidoc.diagramServerUrl",
               defaultValue = "https://kroki.komet.sh")
    String diagramServerUrl;

    /** Shared docinfo directory. */
    @Parameter(property = "ike.asciidoc.sharedAsciidocDir",
               defaultValue = "${project.build.directory}/ike-doc-resources/shared-asciidoc")
    File sharedAsciidocDir;

    // ── Project attributes (injected by Maven) ────────────────────────

    @Parameter(defaultValue = "${project.version}", readonly = true)
    String projectVersion;

    @Parameter(defaultValue = "${project.name}", readonly = true)
    String projectName;

    // ── Validation ────────────────────────────────────────────────────

    /** Check the outputs for unresolved includes, broken cross references and missing images. */
    @Parameter(property = "ike.asciidoc.validate", defaultValue = "true")
    boolean validate;

    /** Fail the build on any validation error. */
    @Parameter(property = "ike.asciidoc.strict", defaultValue = "false")
    boolean strict;

    // ── Output mode ──────────────────────────────────────────────────

    /**
     * Generate standalone HTML documents (with head/body shell).
     * Set to {@code false} for embedded body fragments suitable for
     * Doxia integration via {@code generatedSiteDirectory}.
     */
    @Parameter(property = "ike.asciidoc.standalone", defaultValue = "true")
    boolean standalone;

    // ── Additional attributes from POM ────────────────────────────────

    /**
     * AsciiDoc attributes, over the shared ones and the project properties.
     * An empty value or {@code true} sets an attribute, {@code false} unsets
     * it, as {@code asciidoctor-maven-plugin} read them.
     */
    @Parameter
    Map<String, String> attributes;

    /** Creates this goal instance. */
    public AsciidocMojo() {}

    @Override
    public void execute() throws MojoException {
        if (skip) {
            getLog().info("ike:asciidoc: skipped");
            return;
        }

        if (!sourceDirectory.isDirectory()) {
            getLog().info("ike:asciidoc: source directory does not exist, skipping — "
                    + sourceDirectory);
            return;
        }

        Set<DocOutput> outputs = enabledOutputs();
        if (outputs.isEmpty()) {
            getLog().info("ike:asciidoc: every output is switched off");
            return;
        }

        getLog().info("ike:asciidoc — source: " + sourceDirectory);

        // Suppress AsciidoctorJ's java.util.logging output to stderr.
        // Our LogHandler routes messages through Maven's logger instead.
        Logger asciidoctorLogger = Logger.getLogger("asciidoctor");
        asciidoctorLogger.setUseParentHandlers(false);
        for (Handler h : asciidoctorLogger.getHandlers()) {
            asciidoctorLogger.removeHandler(h);
        }
        asciidoctorLogger.setLevel(Level.ALL);

        try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
            // Route AsciidoctorJ log messages through Maven's logger
            MavenLogHandler logHandler = new MavenLogHandler(getLog(), strict);
            asciidoctor.registerLogHandler(logHandler);

            // The Koncept extensions register through their service file when
            // Asciidoctor is created. These three are registered here as well,
            // so the goal does not depend on ServiceLoader visibility inside
            // the plugin realm. They stay for the whole run.
            asciidoctor.getExtensionRegistry()
                    .inlineMacro(KonceptInlineMacro.class);
            asciidoctor.getConverterRegistry().register(TypstConverter.class);
            // The [koncept-tree] block (indented Koncept chips;
            // IKE-Network/ike-issues#827). Declines to a literal block outside
            // the html5 family.
            asciidoctor.getExtensionRegistry()
                    .block(KonceptTreeBlockProcessor.class);
            // The [plantuml] and [graphviz] blocks, drawn by the Kroki server
            // (IKE-Network/ike-issues#1442).
            asciidoctor.getExtensionRegistry()
                    .block(PlantUmlBlockProcessor.class)
                    .block(GraphvizBlockProcessor.class);
            // The ike source highlighter the shared attributes choose
            // (IKE-Network/ike-issues#1442).
            IkeSourceHighlighter.register(asciidoctor);

            boolean hadErrors = false;
            for (DocOutput output : outputs) {
                hadErrors |= !tryConvert(asciidoctor, output, logHandler);
            }
            if (hadErrors && strict) {
                throw new MojoException(
                        "ike:asciidoc: one or more outputs failed (strict mode)");
            }
            List<String> fatal = logHandler.fatal();
            if (!fatal.isEmpty() && strict) {
                throw new MojoException("ike:asciidoc: " + fatal.size()
                        + (fatal.size() == 1 ? " fatal finding: " : " fatal findings, the first: ")
                        + fatal.getFirst() + " (strict mode)");
            }
            if (!fatal.isEmpty()) {
                getLog().info("ike:asciidoc: " + fatal.size()
                        + (fatal.size() == 1 ? " fatal finding" : " fatal findings")
                        + ", which would fail a strict build");
            }
        }

        if (validate) {
            validateOutputs(outputs);
        }
    }

    /**
     * The outputs whose switch is on, in the order the profile ran them.
     *
     * @return the outputs to write
     */
    Set<DocOutput> enabledOutputs() {
        Set<DocOutput> outputs = EnumSet.noneOf(DocOutput.class);
        for (DocOutput output : DocOutput.values()) {
            boolean skipped = switch (output) {
                case HTML -> skipHtml;
                case HTML_SINGLE -> skipHtmlSingle;
                case PRINT_HTML_PRINCE -> skipPrince;
                case PRINT_HTML_AH -> skipAh;
                case PRINT_HTML_WEASYPRINT -> skipWeasyprint;
                case DOCBOOK_XEP -> skipXep;
                case DOCBOOK_FOP -> skipFop;
                case TYPST -> skipTypst;
            };
            if (!skipped) {
                outputs.add(output);
            }
        }
        return outputs;
    }

    /**
     * Attempt one output, logging a failure instead of throwing it. The
     * failure is a warning unless strict mode fails the build for it, so a
     * build that passes shows no errors.
     *
     * @return true if the conversion succeeded, false on error
     */
    private boolean tryConvert(Asciidoctor asciidoctor, DocOutput output,
                               MavenLogHandler logHandler) {
        try {
            convert(asciidoctor, output, logHandler);
            return true;
        } catch (MojoException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            String message = "ike:asciidoc: " + output.folder() + " conversion failed — "
                    + e.getMessage() + (cause != e ? " (" + cause + ")" : "");
            if (strict) {
                getLog().error(message);
            } else {
                getLog().warn(message);
            }
            getLog().debug("ike:asciidoc: " + output.folder() + " conversion failure", cause);
            return false;
        }
    }

    /**
     * Write one output: copy the resources, then convert its documents with
     * its postprocessors registered for this output alone.
     *
     * @param asciidoctor the AsciidoctorJ instance
     * @param output      the output
     * @param logHandler  told which document is being converted
     */
    private void convert(Asciidoctor asciidoctor, DocOutput output, MavenLogHandler logHandler)
            throws MojoException {
        File outDir = outputFolder(output);
        outDir.mkdirs();

        getLog().info("  output: " + output.folder() + " (" + output.backend().asciidoctorName()
                + ") → " + outDir);

        ExtensionGroup postprocessors = null;
        if (!output.postprocessors().isEmpty()) {
            postprocessors = asciidoctor.createGroup();
            for (Class<? extends Postprocessor> postprocessor : output.postprocessors()) {
                postprocessors.postprocessor(postprocessor);
            }
            postprocessors.register();
        }

        try {
            AsciidocSources.copyResources(sourceDirectory.toPath(), outDir.toPath());
            Options options = buildOptions(output, outDir, buildAttributes(output));
            List<File> sources = sourcesOf(output);
            warnOfOverwrites(output, sources);
            for (File source : sources) {
                logHandler.converting(documentName(source.toPath()));
                asciidoctor.convertFile(source, options);
            }
            // Embedded mode: rename .html → .xhtml for Doxia XHTML parser
            if (!standalone && output == DocOutput.HTML) {
                renameHtmlToXhtml(outDir);
            }
        } catch (MojoException e) {
            throw e;
        } catch (UncheckedIOException e) {
            throw new MojoException("Resources not copied for " + output.folder(), e);
        } catch (Exception e) {
            throw new MojoException(
                    "AsciidoctorJ conversion failed for " + output.folder(), e);
        } finally {
            logHandler.converting(null);
            if (postprocessors != null) {
                postprocessors.unregister();
            }
        }
    }

    /**
     * Warn of each document written over an earlier one of the same name in
     * this output's flat folder, as {@code asciidoctor-maven-plugin} did.
     */
    private void warnOfOverwrites(DocOutput output, List<File> sources) {
        List<Path> documents = sources.stream().map(File::toPath).toList();
        for (AsciidocSources.Overwrite overwrite : AsciidocSources.overwrites(documents)) {
            getLog().warn(output.folder() + ": " + documentName(overwrite.later())
                    + " is written over " + documentName(overwrite.earlier())
                    + ", which has the same name");
        }
    }

    /** A document's path below the source directory, as messages name it. */
    private String documentName(Path document) {
        Path root = sourceDirectory.toPath().toAbsolutePath().normalize();
        Path path = document.toAbsolutePath().normalize();
        return path.startsWith(root)
                ? root.relativize(path).toString().replace(File.separatorChar, '/')
                : path.toString();
    }

    /**
     * The folder an output is written to. In embedded mode the browser HTML
     * goes straight into the output directory, for the Doxia site.
     */
    private File outputFolder(DocOutput output) {
        if (!standalone && output == DocOutput.HTML) {
            return outputDirectory;
        }
        return new File(outputDirectory, output.folder());
    }

    /** The documents an output converts. */
    private List<File> sourcesOf(DocOutput output) throws MojoException {
        if (sourceDocumentName != null && output.sourceDocumentOnly()) {
            File sourceFile = new File(sourceDirectory, sourceDocumentName);
            if (!sourceFile.isFile()) {
                throw new MojoException("Source document not found: " + sourceFile);
            }
            return List.of(sourceFile);
        }
        try {
            return AsciidocSources.documents(sourceDirectory.toPath()).stream()
                    .map(Path::toFile)
                    .toList();
        } catch (UncheckedIOException e) {
            throw new MojoException("Could not read " + sourceDirectory, e);
        }
    }

    /** The attributes of one output; see {@link AsciidocAttributeSet}. */
    private Attributes buildAttributes(DocOutput output) {
        AsciidocAttributeSet.Settings settings = new AsciidocAttributeSet.Settings(
                projectVersion, projectName, sourceDirectory, outputDirectory,
                sharedAsciidocDir, diagramServerUrl, htmlToc, htmlTocLevels,
                typstRoot != null ? typstRoot : sourceDirectory.getAbsoluteFile(),
                projectProperties(),
                attributes);
        AttributesBuilder builder = Attributes.builder();
        AsciidocAttributeSet.forOutput(output, settings).forEach(builder::attribute);
        return builder.build();
    }

    /**
     * The project's properties as they stand now, with those set during the
     * build, as {@code asciidoctor-maven-plugin} read them.
     */
    private Map<String, String> projectProperties() {
        if (project == null) {
            return Map.of();
        }
        if (session == null) {
            return project.getModel().getProperties();
        }
        return session.getService(org.apache.maven.api.services.ProjectManager.class)
                .getProperties(project);
    }

    /** The options of one output: each document is written under its own name. */
    private Options buildOptions(DocOutput output, File outDir, Attributes attrs) {
        return Options.builder()
                .backend(output.backend().asciidoctorName())
                .toDir(outDir)
                .safe(SafeMode.UNSAFE)
                .mkDirs(true)
                .standalone(standalone)
                .baseDir(baseDir)
                .attributes(attrs)
                .build();
    }

    /** HTML void elements that must be self-closed for XHTML compliance. */
    private static final java.util.regex.Pattern VOID_ELEMENT =
            java.util.regex.Pattern.compile(
                    "<(area|base|br|col|embed|hr|img|input|link|meta|source|track|wbr)"
                    + "(\\s[^>]*)?>",
                    java.util.regex.Pattern.CASE_INSENSITIVE);

    /**
     * Convert embedded HTML fragments to Doxia-compatible XHTML files:
     * wrap in a single root {@code <div>}, self-close void elements,
     * and rename {@code .html → .xhtml} so the Doxia XHTML parser
     * discovers them in {@code generatedSiteDirectory/xhtml/}.
     */
    private void renameHtmlToXhtml(File dir) throws MojoException {
        File[] htmlFiles = dir.listFiles((d, name) -> name.endsWith(".html"));
        if (htmlFiles == null) return;
        for (File html : htmlFiles) {
            try {
                String content = Files.readString(html.toPath());
                // Self-close void elements: <br> → <br/>, <col ...> → <col .../>
                content = VOID_ELEMENT.matcher(content).replaceAll(mr -> {
                    String tag = mr.group(1);
                    String attrs = mr.group(2);
                    if (attrs == null || attrs.isEmpty()) return "<" + tag + "/>";
                    // Strip trailing space before closing
                    return "<" + tag + attrs.stripTrailing() + "/>";
                });
                // Wrap in root <div> with an <h1> title (Sentry skin
                // expects h1 for navigation). Extract title from first
                // <h2> if present, or use the filename.
                String title = extractTitle(content, html.getName());
                String wrapped = "<div class=\"ike-asciidoc\">\n"
                        + "<h1 id=\"doc-title\">" + title + "</h1>\n"
                        + content + "\n</div>\n";
                String xhtmlName = html.getName().replaceFirst("\\.html$", ".xhtml");
                Path xhtml = html.toPath().resolveSibling(xhtmlName);
                Files.writeString(xhtml, wrapped);
                Files.delete(html.toPath());
                getLog().debug("Wrapped and renamed " + html.getName() + " → " + xhtmlName);
            } catch (IOException e) {
                throw new MojoException(
                        "Failed to convert " + html + " to XHTML", e);
            }
        }
    }

    /** Extract a title from embedded HTML content for use as the page h1. */
    private String extractTitle(String html, String fallbackFilename) {
        // Asciidoctor's embedded mode omits the doc title (= Title) but
        // includes section titles as <h2>. The first <h2> is usually the
        // first section heading, not the doc title. Instead, look for the
        // document title in the preamble or use the AsciiDoc = Title which
        // Asciidoctor puts in a <h1> with id="document-title" even in
        // embedded mode if showtitle is set. Failing that, derive from
        // the source filename.
        java.util.regex.Matcher h1 = java.util.regex.Pattern.compile("<h1[^>]*>([^<]+)</h1>")
                .matcher(html);
        if (h1.find()) return h1.group(1);
        // Fall back to filename without extension
        return fallbackFilename.replaceFirst("\\.[^.]+$", "")
                .replace('-', ' ').replace('_', ' ');
    }

    /**
     * Check the written outputs and report what the checks find, as
     * warnings. The findings fail the build only in strict mode, and only
     * then are those that fail it logged as errors, so a build that passes
     * shows no errors (KEC, IKE-Network/ike-issues#1440).
     */
    private void validateOutputs(Set<DocOutput> outputs) throws MojoException {
        OutputValidator validator = new OutputValidator();
        List<OutputValidator.Issue> allIssues = new ArrayList<>();

        for (DocOutput output : outputs) {
            Path dir = outputFolder(output).toPath();
            try {
                allIssues.addAll(validator.validate(dir, output.backend()));
            } catch (IOException e) {
                getLog().warn("Validation failed for " + dir + ": " + e.getMessage());
            }
        }

        if (!allIssues.isEmpty()) {
            long errors = allIssues.stream()
                    .filter(i -> i.severity() == OutputValidator.Severity.ERROR)
                    .count();

            for (OutputValidator.Issue issue : allIssues) {
                if (strict && issue.severity() == OutputValidator.Severity.ERROR) {
                    getLog().error(issue.toString());
                } else {
                    getLog().warn(issue.toString());
                }
            }

            getLog().info("Validation: " + allIssues.size() + " finding(s), "
                    + errors + " of them would fail a strict build");

            if (strict && errors > 0) {
                throw new MojoException(
                        "ike:asciidoc validation failed with " + errors + " error(s)");
            }
        } else {
            getLog().info("Validation: clean");
        }
    }

    // ── Log handler ────────────────────────────────────────────────

    /**
     * Routes AsciidoctorJ log messages through Maven's logger. Eliminates the
     * raw {@code [WARNING] [stderr] SEVERE:} output of the Java logger
     * {@code asciidoctor}.
     *
     * <p>Asciidoctor's warnings and errors are Maven warnings: they never
     * fail the build, so a build that passes shows no errors (KEC,
     * IKE-Network/ike-issues#1440). {@code asciidoctor-maven-plugin} logged
     * them at INFO. A message Asciidoctor gives no place in a source file
     * names the document being converted.
     *
     * <p>A fatal message is kept by the handler, and only an extension logs
     * one. In strict mode it is a Maven error, and the goal fails the build
     * for it once every output is written. In any other mode it is a Maven
     * warning like the rest, and the goal says how many a strict build would
     * fail for (KEC, 2026-12-29, IKE-Network/ike-issues#1520).
     */
    static class MavenLogHandler implements LogHandler {

        private final Log log;
        private final boolean strict;
        private final java.util.Set<String> seen = new java.util.HashSet<>();
        private final List<String> fatal = new java.util.concurrent.CopyOnWriteArrayList<>();
        private volatile String document;

        /**
         * A handler for a build that is not strict: a fatal message is a
         * warning.
         *
         * @param log the Maven log the messages go to
         */
        MavenLogHandler(Log log) {
            this(log, false);
        }

        /**
         * A handler for a build of the given mode.
         *
         * @param log    the Maven log the messages go to
         * @param strict whether a fatal message is a Maven error, as it is
         *               in a strict build, which fails for it
         */
        MavenLogHandler(Log log, boolean strict) {
            this.log = log;
            this.strict = strict;
        }

        /**
         * The document being converted, named in a message that has no place.
         *
         * @param document the document's name, or null between documents
         */
        void converting(String document) {
            this.document = document;
        }

        /**
         * The fatal messages logged so far, each once, in the order they came.
         *
         * @return the messages, each with its place
         */
        List<String> fatal() {
            return List.copyOf(fatal);
        }

        @Override
        public void log(LogRecord record) {
            String source = "";
            if (record.getCursor() != null && record.getCursor().getFile() != null) {
                source = record.getCursor().getFile();
                if (record.getCursor().getLineNumber() > 0) {
                    source += ":" + record.getCursor().getLineNumber();
                }
                source += " — ";
            } else if (document != null) {
                source = document + " — ";
            }
            String msg = source + record.getMessage();

            // Deduplicate: AsciidoctorJ logs the same error from parser and converter
            String key = record.getSeverity() + "|" + msg;
            if (!seen.add(key)) return;

            Severity severity = record.getSeverity();
            if (severity == Severity.FATAL) {
                fatal.add(msg);
                if (strict) {
                    log.error(msg);
                } else {
                    log.warn(msg);
                }
            } else if (severity == Severity.ERROR || severity == Severity.WARN) {
                log.warn(msg);
            } else if (severity == Severity.INFO) {
                log.info(msg);
            } else {
                log.debug(msg);
            }
        }
    }
}
