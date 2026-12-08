package network.ike.docs.koncept;

import org.asciidoctor.Asciidoctor;
import org.asciidoctor.jruby.extension.spi.ExtensionRegistry;

/**
 * SPI entry point for automatic registration of Koncept extensions
 * with AsciidoctorJ.
 * <p>
 * Registered via {@code META-INF/services/org.asciidoctor.jruby.extension.spi.ExtensionRegistry}.
 * When this JAR is on the classpath of the {@code asciidoctor-maven-plugin},
 * the extensions are activated automatically — no explicit configuration required.
 */
public class KonceptExtensionRegistry implements ExtensionRegistry {

    /** Creates a new extension registry instance. */
    public KonceptExtensionRegistry() {
    }

    @Override
    public void register(Asciidoctor asciidoctor) {
        // Always register the inline macro — works with all backends
        asciidoctor.javaExtensionRegistry()
                .inlineMacro(KonceptInlineMacro.class);

        // The koncept-identicon-figure::Target[] and koncept-badge-anatomy::Target[] block
        // macros: real, captioned figures (per the image standards — block title + alt text)
        // rendered at conversion time from the same primitives the badges use — the LifeHash
        // identicon and the KonceptKind sigil data — for front matter that teaches the badge
        // language (ike-issues#883). Safe for all backends: data URIs on the html family,
        // content-addressed PNG files on DocBook.
        asciidoctor.javaExtensionRegistry()
                .blockMacro(KonceptIdenticonFigureBlockMacro.class);
        asciidoctor.javaExtensionRegistry()
                .blockMacro(KonceptBadgeAnatomyBlockMacro.class);

        // The koncept-sigil:kind[] inline macro: a component-kind sigil on its own (amber D,
        // green S, violet P, the grey stamp pentagon, red ?) rendered from the same locked
        // KonceptKind/StampSigilGeometry data as the badges — for prose that talks about the
        // sigil scheme itself (ike-issues#883). Safe for all backends: SVG on the html family,
        // letter-glyph/name text elsewhere.
        asciidoctor.javaExtensionRegistry()
                .inlineMacro(KonceptSigilInlineMacro.class);

        // The [koncept-tree] block: an indented list of Koncept chips — the static projection of
        // the live assistant tree (IKE-Network/ike-issues#827). Renders on the html5 family;
        // declines gracefully to a literal block on other backends. Safe for all backends.
        asciidoctor.javaExtensionRegistry()
                .block(KonceptTreeBlockProcessor.class);

        // The [decision-tree] block: the static projection of the decision-tree block the
        // assistant surface renders live (dev-decision-tree-blocks) — the Graphviz figure the
        // regulatory topics hand-write and the worked table beneath it, generated from the
        // block. Re-parses AsciiDoc and draws its own figures, so it is backend-agnostic.
        asciidoctor.javaExtensionRegistry()
                .block(DecisionTreeBlockProcessor.class);
        // The [graphlet-model] block: the model of a decision, its tree and its parameters together,
        // parameters reading the document's ANF statements by name (dev-decision-point-knowledge). It
        // tables the parameters at the values the tree runs at and keeps its text for the renderings
        // after it: [decision-tree, model=<id>] draws the tree, [tornado, model=<id>] the tornado.
        // Backend-agnostic, as the decision tree is.
        asciidoctor.javaExtensionRegistry()
                .block(GraphletModelBlockProcessor.class);
        asciidoctor.javaExtensionRegistry()
                .block(TornadoBlockProcessor.class);
        // The [complex-concept] block: the static projection of the complex concept editor the
        // assistant surface draws (dev-decision-point-knowledge) — the concept, its definition and
        // its expansion, each prerequisite an ANF statement in a table row. A decision tree later in
        // the document whose root names it says which decision point it decides. Backend-agnostic.
        asciidoctor.javaExtensionRegistry()
                .block(ComplexConceptBlockProcessor.class);
        // The [anf] block: an ANF statement drawn as a small table, its type and name above, one row
        // per field beneath (dev-anf-adoc-representation). Named, it is remembered so a decision tree
        // later in the document lists the statements its nodes hold. Backend-agnostic.
        asciidoctor.javaExtensionRegistry()
                .block(AnfBlockProcessor.class);

        // The [calculator] and [calculate] blocks: the static projection of the calculator profile
        // the assistant surface renders live (dev-calculator-blocks) — the method's inputs as a
        // table, the record's input rail, result and tornado, and the share a tree later in the
        // document reads as a parameter. Backend-agnostic, as the decision tree is.
        asciidoctor.javaExtensionRegistry()
                .block(CalculatorBlockProcessor.class);
        asciidoctor.javaExtensionRegistry()
                .block(CalculateBlockProcessor.class);

        // The [plantuml] and [graphviz] blocks: drawn by the Kroki server that
        // diagram-server-url names, kept in a cache, and placed as image blocks, as the
        // asciidoctor-diagram gem placed them before the build moved off JRuby
        // (IKE-Network/ike-issues#1442). Backend-agnostic: the converter inlines or links the SVG.
        asciidoctor.javaExtensionRegistry()
                .block(PlantUmlBlockProcessor.class);
        asciidoctor.javaExtensionRegistry()
                .block(GraphvizBlockProcessor.class);

        // The ike source highlighter (:source-highlighter: ike): colors source blocks with the
        // tokenizers Komet colors an IKE Document's text with, in place of CodeRay and Rouge
        // (IKE-Network/ike-issues#1442). Asciidoctor uses it on the html family only.
        IkeSourceHighlighter.register(asciidoctor);

        // The koncept-narrative::Identifier[] block macro: splices a koncept's curated,
        // long-form narrative field into the document as real AsciiDoc source, re-parsed so
        // embedded k: chips resolve normally (IKE-Network/ike-issues#879). Safe for all
        // backends — parseContent is backend-agnostic.
        asciidoctor.javaExtensionRegistry()
                .blockMacro(KonceptNarrativeBlockMacro.class);

        // The koncept-pattern-list::[] block macro: a dedicated "List of Patterns" index —
        // the "List of Tables"/"List of Figures" book convention, styled like the document's
        // own table of contents — one entry per kind: pattern koncept, linking to its full
        // shape in the Koncept Glossary (IKE-Network/ike-issues#880). A plain HTML pass
        // block — safe for the html5 family; renders as an inert raw-HTML passthrough on
        // other backends.
        asciidoctor.javaExtensionRegistry()
                .blockMacro(KonceptPatternListBlockMacro.class);

        // The koncept-pattern-table::Identifier[] block macro: a pattern's shape as a
        // real, captioned/numbered, xref-able AsciiDoc table — one Model Feature
        // (referenced component, then each field) per three-row group, k: badges in the
        // cells (IKE-Network/ike-issues#883). Safe for all backends — parseContent is
        // backend-agnostic, and the emitted source is plain AsciiDoc table markup.
        asciidoctor.javaExtensionRegistry()
                .blockMacro(KonceptPatternTableBlockMacro.class);

        // include::k:uuid=<id>[title="…"]: a document included by its identity, as Komet writes
        // it (IKE-Network/ike-issues#1313). The file whose header names the identity with
        // :document-id: is included where one is under the document's source folder; otherwise
        // one line says the document is kept in a knowledge base. Safe for all backends: it
        // pushes AsciiDoc source.
        asciidoctor.javaExtensionRegistry()
                .includeProcessor(DocumentIdIncludeProcessor.class);

        // Tag [preface]/[appendix] etc. with front-/back-matter roles so the
        // loose-leaf print stylesheet can route them (chapter numbering
        // excludes them, keeping composite folios aligned with section
        // numbers). AST-only treeprocessor — safe for all backends.
        // See dev-pdf-loose-leaf-variant; IKE-Network/ike-issues#558.
        asciidoctor.javaExtensionRegistry()
                .treeprocessor(FrontBackMatterTreeprocessor.class);

        // The comprehensive (koncept-glossary-all) glossary, grouped by taxonomy
        // section into real, TOC-visible AST sections (IKE-Network/ike-issues#877).
        // AST-only treeprocessor — safe for every backend; no-ops unless
        // koncept-glossary-all is set, and defers to KonceptGlossaryProcessor for
        // DocBook (see its own javadoc for why).
        asciidoctor.javaExtensionRegistry()
                .treeprocessor(KonceptGlossaryTreeprocessor.class);

        // The glossary Postprocessor is NOT registered here: idoc:asciidoc
        // registers it, with EmptyParagraphPostprocessor, for each output
        // that runs it (its DocOutput), so each output chooses its
        // postprocessors. It was kept out of the SPI first because the
        // retired Prawn backend crashed on any Postprocessor
        // (IKE-Network/ike-issues#1442).
    }
}
