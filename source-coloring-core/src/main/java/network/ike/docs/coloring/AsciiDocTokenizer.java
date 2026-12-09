/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.coloring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static network.ike.docs.coloring.TokenKind.ANNOTATION;
import static network.ike.docs.coloring.TokenKind.ATTRIBUTE_VALUE;
import static network.ike.docs.coloring.TokenKind.BUILTIN;
import static network.ike.docs.coloring.TokenKind.COMMENT;
import static network.ike.docs.coloring.TokenKind.EMPHASIS;
import static network.ike.docs.coloring.TokenKind.HEADING;
import static network.ike.docs.coloring.TokenKind.KEY;
import static network.ike.docs.coloring.TokenKind.KEYWORD;
import static network.ike.docs.coloring.TokenKind.LINK;
import static network.ike.docs.coloring.TokenKind.MARK;
import static network.ike.docs.coloring.TokenKind.MARKUP;
import static network.ike.docs.coloring.TokenKind.MONO;
import static network.ike.docs.coloring.TokenKind.PREPROCESSOR;
import static network.ike.docs.coloring.TokenKind.STRONG;
import static network.ike.docs.coloring.TokenKind.TITLE;
import static network.ike.docs.coloring.TokenKind.VARIABLE;

/**
 * AsciiDoc, read line by line as Asciidoctor reads it: the structure of a line first, a section title, an
 * attribute entry, a block's attribute line or delimiter, a list marker, then the inline markup of its text.
 * The tokenizer keeps the state a line cannot show on its own: inside a comment block every line is a comment,
 * and inside a source block the lines are read in the block's own language, so a Java listing in a document is
 * colored as Java. Preprocessor directives are read on every line, inside a source block too, and the lines
 * an include brings in after one are the block's, as Komet's text view lays them out.
 *
 * <p>A knowledge block, a listing or an open block whose style is one of a {@link BlockNotation}'s, is read in
 * block notation, and the term of a description list is a key.
 */
final class AsciiDocTokenizer implements Tokenizer {

    /** How deep a document in a source block of a document is read as AsciiDoc. */
    private static final int MAX_DEPTH = 4;

    private static final Pattern DIRECTIVE =
            Pattern.compile("^\\\\?(include|ifdef|ifndef|ifeval|endif)::([^\\[]*)(\\[.*\\])[ \\t]*$");
    private static final Pattern LINE_COMMENT = Pattern.compile("^//(?!/)");
    private static final Pattern VERBATIM = Pattern.compile("^(-{4,}|\\.{4,}|\\+{4,}|/{4,})[ \\t]*$");
    private static final Pattern FENCE = Pattern.compile("^```[ \\t]*([\\w+#.-]*)[ \\t]*$");
    private static final Pattern COMPOUND = Pattern.compile("^(?:={4,}|\\*{4,}|_{4,}|--|[|,:!]={3,})[ \\t]*$");
    private static final Pattern BLOCK_ATTRIBUTES = Pattern.compile("^\\[(?:[^\\[\\]]|\\[[^\\[\\]]*\\])*\\][ \\t]*$");
    private static final Pattern BLOCK_TITLE = Pattern.compile("^\\.[^\\s.]");
    private static final Pattern SECTION = Pattern.compile("^(?:={1,6}|#{1,6})[ \\t]+\\S");
    private static final Pattern ATTRIBUTE_ENTRY = Pattern.compile("^(:!?\\w[\\w-]*!?:)(?:[ \\t]+(.*?))?[ \\t]*$");
    private static final Pattern BLOCK_MACRO = Pattern.compile("^([a-zA-Z][\\w-]*::)([^\\[\\s]*)\\[(.*)\\][ \\t]*$");
    private static final Pattern BREAK = Pattern.compile("^(?:'{3,}|<{3,}|\\*{3}|-{3}|- - -|\\* \\* \\*)[ \\t]*$");
    private static final Pattern CONTINUATION = Pattern.compile("^\\+[ \\t]*$");
    private static final Pattern ADMONITION = Pattern.compile("^(?:NOTE|TIP|IMPORTANT|WARNING|CAUTION):(?=[ \\t])");
    private static final Pattern LIST_MARKER = Pattern.compile(
            "^[ \\t]*(\\*{1,5}|-|\\.{1,5}|\\d+\\.|[a-zA-Z]\\.|[ivxIVX]+\\)|<(?:\\d+|\\.)>)[ \\t]+(\\[[ xX*]\\])?(?=[ \\t]*\\S)");
    private static final Pattern DESCRIPTION = Pattern.compile("^[ \\t]*(\\S.*?)(:{2,4}|;;)(?=[ \\t]|$)");
    private static final Pattern CELL = Pattern.compile("(?:^|(?<=[ \\t]))[\\d.+*<^>]*[adehlmsv]?\\|");
    private static final String CALLOUT = "(?:(?://|#|--|;;)[ \\t]*)?(?:<(?:\\d+|\\.)>|<!--(?:\\d+|\\.)-->)";
    private static final Pattern CALLOUTS = Pattern.compile("(?:[ \\t]*" + CALLOUT + ")+[ \\t]*$");

    /** The inline markup of a line's text, in the order Asciidoctor gives it precedence. */
    private static final Pattern INLINE = Pattern.compile(String.join("|",
            "(?<escape>\\\\[*_`#{+<\\[\\\\])",
            "(?<attribute>\\{[A-Za-z0-9_][\\w-]*\\})",
            "(?<xref><<[^<>\\n]+?>>)",
            "(?<anchor>\\[\\[[^\\[\\]\\n]+\\]\\])",
            "(?<index>\\({2,3}[^()\\n]+\\){2,3})",
            "(?<url>(?<![\\w/])(?:(?:https?|ftp|irc|file)://|mailto:)[^\\s\\[\\]<>]*[^\\s\\[\\]<>.,;:!?)'\"]"
                    + "(?:\\[(?:[^\\]\\\\\\n]|\\\\.)*\\])?)",
            "(?<macro>(?<![\\w:])(?<name>[a-zA-Z][\\w-]*:)(?<target>[^\\s\\[\\]]*)\\[(?<text>(?:[^\\]\\\\\\n]|\\\\.)*)\\])",
            "(?<pass>\\+\\+\\+.+?\\+\\+\\+|(?<![\\w+])\\+\\+(?=\\S).+?\\+\\+|(?<![\\w+])\\+[^+\\s](?:[^+\\n]*?[^+\\s])?\\+(?![\\w+]))",
            "(?<strong>\\*\\*(?=\\S).+?\\*\\*|(?<![\\w*])\\*[^*\\s](?:[^*\\n]*?[^*\\s])?\\*(?![\\w*]))",
            "(?<emphasis>__(?=\\S).+?__|(?<![\\w_])_[^_\\s](?:[^_\\n]*?[^_\\s])?_(?![\\w_]))",
            "(?<mono>``(?=\\S).+?``|(?<![\\w`])`[^`\\s](?:[^`\\n]*?[^`\\s])?`(?![\\w`]))",
            "(?<mark>(?:\\[[^\\]\\n]*\\])?(?:##(?=\\S).+?##|(?<![\\w#])#[^#\\s](?:[^#\\n]*?[^#\\s])?#(?![\\w#])))",
            "(?<hardbreak>(?<=[ \\t])\\+$)"));

    /** The inline macros whose bracketed text is itself inline markup. */
    private static final Set<String> MACROS_WITH_TEXT = Set.of("footnote:", "link:", "xref:", "mailto:", "k:");
    /** The inline macros that are links. */
    private static final Set<String> LINK_MACROS = Set.of("link:", "xref:", "mailto:");

    /** The block styles read in block notation, and its joining words. */
    private final BlockNotation notation;
    /** The tokenizer of {@link #notation}. */
    private final Tokenizer notationTokenizer;

    /**
     * A tokenizer that reads knowledge blocks in a notation.
     *
     * @param notation the block styles read in block notation, and its joining words
     */
    AsciiDocTokenizer(BlockNotation notation) {
        this.notation = Objects.requireNonNull(notation, "notation");
        this.notationTokenizer = Grammars.blockNotation(notation);
    }

    @Override
    public String language() {
        return "asciidoc";
    }

    @Override
    public List<Token> tokens(CharSequence text) {
        return tokens(text, 0);
    }

    private List<Token> tokens(CharSequence text, int depth) {
        List<Token> out = new ArrayList<>();
        new Reader(text, depth, out).read();
        out.sort(Comparator.comparingInt(Token::start));
        return Tokens.tidy(out, text);
    }

    /** One reading of one text, with the state its lines leave. */
    private final class Reader {
        private final CharSequence text;
        private final int depth;
        private final List<Token> out;
        private final int[] starts;
        private final int[] ends;
        /** The document's {@code source-language}, which a listing with no style is read in. */
        private String sourceLanguage;
        /** The style the last attribute line gave the next block, or {@code null}. */
        private String style;
        /** The language the last attribute line gave a source block, or {@code null}. */
        private String language;
        /** Whether the last line was text of a paragraph or a list item, which the next text line continues. */
        private boolean paragraph;
        /** The delimiter of the table the line is in, or {@code null}. */
        private String table;

        Reader(CharSequence text, int depth, List<Token> out) {
            this.text = text;
            this.depth = depth;
            this.out = out;
            List<int[]> lines = new ArrayList<>();
            int start = 0;
            for (int i = 0; i <= text.length(); i++) {
                if (i == text.length() || text.charAt(i) == '\n') {
                    int end = i > start && text.charAt(i - 1) == '\r' ? i - 1 : i;
                    lines.add(new int[] {start, end});
                    start = i + 1;
                }
            }
            starts = lines.stream().mapToInt(l -> l[0]).toArray();
            ends = lines.stream().mapToInt(l -> l[1]).toArray();
        }

        private String line(int index) {
            return text.subSequence(starts[index], ends[index]).toString();
        }

        void read() {
            int count = starts.length;
            for (int i = 0; i < count; i++) {
                String line = line(i);
                int s = starts[i];
                if (line.isBlank()) {
                    paragraph = false;
                    continue;
                }
                if (directive(line, s) ) {
                    continue;
                }
                if (LINE_COMMENT.matcher(line).find()) {
                    add(s, ends[i], COMMENT);
                    continue;
                }
                Matcher verbatim = VERBATIM.matcher(line);
                Matcher fence = FENCE.matcher(line);
                if (verbatim.matches() || fence.matches()) {
                    boolean fenced = !verbatim.matches();
                    String delimiter = fenced ? "```" : verbatim.group(1);
                    int close = close(i + 1, delimiter);
                    if (delimiter.charAt(0) == '/') {
                        for (int k = i; k <= close && k < count; k++) {
                            add(starts[k], ends[k], COMMENT);
                        }
                    } else {
                        add(s, ends[i], MARKUP);
                        if (close < count) {
                            add(starts[close], ends[close], MARKUP);
                        }
                        embed(i + 1, Math.min(close, count), verbatimLanguage(delimiter, fenced ? fence.group(1) : null),
                                delimiter.charAt(0) != '+');
                    }
                    i = close;
                    clearBlock();
                    continue;
                }
                if (!paragraph && style != null && verbatimStyle(style)) {
                    int end = paragraphEnd(i);
                    embed(i, end, "source".equals(style) ? language : "pass".equals(style) ? "xml" : null,
                            !"pass".equals(style));
                    i = end - 1;
                    clearBlock();
                    continue;
                }
                if (!paragraph && table == null && Character.isWhitespace(line.charAt(0))
                        && !LIST_MARKER.matcher(line).find() && !DESCRIPTION.matcher(line).find()) {
                    int end = paragraphEnd(i);
                    embed(i, end, null, true);
                    i = end - 1;
                    clearBlock();
                    continue;
                }
                if (COMPOUND.matcher(line).matches()) {
                    add(s, ends[i], MARKUP);
                    String delimiter = line.strip();
                    if ("--".equals(delimiter) && notation.reads(style)) {
                        int close = close(i + 1, delimiter);
                        if (close < count) {
                            add(starts[close], ends[close], MARKUP);
                        }
                        embed(i + 1, Math.min(close, count), BlockNotation.LANGUAGE, false);
                        i = close;
                        clearBlock();
                        continue;
                    }
                    if ("|,:!".indexOf(delimiter.charAt(0)) >= 0) {
                        table = delimiter.equals(table) ? null : table == null ? delimiter : table;
                    }
                    clearBlock();
                    continue;
                }
                if (BLOCK_ATTRIBUTES.matcher(line).matches()) {
                    add(s, ends[i], ANNOTATION);
                    attributes(line.strip());
                    paragraph = false;
                    continue;
                }
                if (!paragraph && structure(line, s)) {
                    continue;
                }
                if (CONTINUATION.matcher(line).matches()) {
                    add(s, ends[i], MARKUP);
                    paragraph = false;
                    continue;
                }
                text(line, s);
            }
        }

        /** Reads a line that can only begin a block: a title, an attribute entry, a block macro, a break. */
        private boolean structure(String line, int s) {
            if (BLOCK_TITLE.matcher(line).find()) {
                add(s, s + line.length(), TITLE);
                return true;
            }
            if (SECTION.matcher(line).find()) {
                add(s, s + line.length(), HEADING);
                style = null;
                language = null;
                return true;
            }
            Matcher entry = ATTRIBUTE_ENTRY.matcher(line);
            if (entry.matches()) {
                add(s + entry.start(1), s + entry.end(1), KEY);
                if (entry.group(2) != null) {
                    add(s + entry.start(2), s + entry.end(2), ATTRIBUTE_VALUE);
                    if (":source-language:".equals(entry.group(1))) {
                        sourceLanguage = entry.group(2).strip();
                    }
                }
                return true;
            }
            Matcher macro = BLOCK_MACRO.matcher(line);
            if (macro.matches()) {
                add(s + macro.start(1), s + macro.end(1), BUILTIN);
                add(s + macro.start(2), s + macro.end(2), LINK);
                inline(line, macro.start(3), macro.end(3), s, depth);
                clearBlock();
                return true;
            }
            if (BREAK.matcher(line).matches()) {
                add(s, s + line.length(), MARKUP);
                clearBlock();
                return true;
            }
            return false;
        }

        /** Reads a line of text: a list item's marker, an admonition's label, table cells, then the inline markup. */
        private void text(String line, int s) {
            int from = 0;
            if (table != null) {
                Matcher cell = CELL.matcher(line);
                while (cell.find()) {
                    inline(line, from, cell.start(), s, depth);
                    add(s + cell.start(), s + cell.end(), MARKUP);
                    from = cell.end();
                }
            } else {
                Matcher admonition = ADMONITION.matcher(line);
                Matcher marker = LIST_MARKER.matcher(line);
                Matcher description = DESCRIPTION.matcher(line);
                if (!paragraph && admonition.find()) {
                    add(s, s + admonition.end(), KEYWORD);
                    from = admonition.end();
                } else if (marker.find()) {
                    add(s + marker.start(1), s + marker.end(1), MARKUP);
                    if (marker.group(2) != null) {
                        add(s + marker.start(2), s + marker.end(2), MARKUP);
                    }
                    from = marker.end();
                } else if (description.find()) {
                    int termEnd = description.start(1) + description.group(1).stripTrailing().length();
                    int before = out.size();
                    inline(line, description.start(1), termEnd, s, depth);
                    fill(s + description.start(1), s + termEnd, before, KEY);
                    add(s + description.start(2), s + description.end(2), MARKUP);
                    from = description.end(2);
                }
            }
            inline(line, from, line.length(), s, depth);
            paragraph = true;
            clearStyle();
        }

        /**
         * Reads the inline markup of part of a line. The pattern is tried only where a span can
         * open, at a markup character or a letter that begins a word, rather than at every
         * character as a search would try it. The spans found are the same, in under half the time.
         */
        private void inline(String line, int from, int to, int s, int level) {
            if (from >= to) {
                return;
            }
            String part = line.substring(from, to);
            int base = s + from;
            Matcher m = INLINE.matcher(part).useTransparentBounds(true);
            int at = 0;
            while (at < part.length()) {
                if (!mayOpen(part, at) || !m.region(at, part.length()).lookingAt()) {
                    at++;
                    continue;
                }
                at = m.end();
                int start = base + m.start();
                int end = base + m.end();
                if (m.start("escape") >= 0 || m.start("pass") >= 0) {
                    continue;
                }
                if (m.start("attribute") >= 0) {
                    add(start, end, VARIABLE);
                } else if (m.start("xref") >= 0 || m.start("url") >= 0) {
                    add(start, end, LINK);
                } else if (m.start("anchor") >= 0) {
                    add(start, end, ANNOTATION);
                } else if (m.start("index") >= 0 || m.start("hardbreak") >= 0) {
                    add(start, end, MARKUP);
                } else if (m.start("macro") >= 0) {
                    String name = m.group("name").toLowerCase(Locale.ROOT);
                    if (LINK_MACROS.contains(name)) {
                        add(base + m.start("name"), base + m.end("target"), LINK);
                    } else {
                        add(base + m.start("name"), base + m.end("name"), BUILTIN);
                        add(base + m.start("target"), base + m.end("target"), LINK);
                    }
                    if (MACROS_WITH_TEXT.contains(name) && level < depth + 2) {
                        inline(line, from + m.start("text"), from + m.end("text"), s, level + 1);
                    }
                } else if (m.start("strong") >= 0) {
                    add(start, end, STRONG);
                } else if (m.start("emphasis") >= 0) {
                    add(start, end, EMPHASIS);
                } else if (m.start("mono") >= 0) {
                    add(start, end, MONO);
                } else if (m.start("mark") >= 0) {
                    add(start, end, MARK);
                }
            }
        }

        /**
         * Gives a kind to the parts of a stretch that the tokens added since a mark leave uncovered, as a
         * description list's term is a key around its inline markup.
         *
         * @param from  the stretch's first offset
         * @param to    the offset after its last
         * @param since how many tokens there were before the stretch was read
         * @param kind  the kind of the uncovered parts
         */
        private void fill(int from, int to, int since, TokenKind kind) {
            List<Token> inner = new ArrayList<>(out.subList(since, out.size()));
            inner.sort(Comparator.comparingInt(Token::start));
            int at = from;
            for (Token token : inner) {
                add(at, Math.min(token.start(), to), kind);
                at = Math.max(at, token.end());
            }
            add(at, to, kind);
        }

        /**
         * Whether an inline span can open at a character: one of the characters a span of
         * {@link #INLINE} begins with, or an ASCII letter no word character stands before, where
         * a URL or an inline macro may begin.
         */
        private static boolean mayOpen(String text, int at) {
            char c = text.charAt(at);
            return switch (c) {
                case '\\', '{', '<', '[', '(', '+', '*', '_', '`', '#' -> true;
                default -> (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') && (at == 0 || !word(text.charAt(at - 1)));
            };
        }

        /** Whether a character is one the pattern's {@code \w} matches. */
        private static boolean word(char c) {
            return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
        }

        /**
         * Reads a preprocessor directive, which Asciidoctor reads on any line.
         *
         * @return whether the line was one
         */
        private boolean directive(String line, int s) {
            Matcher d = DIRECTIVE.matcher(line);
            if (!d.matches()) {
                return false;
            }
            add(s, s + d.start(2), PREPROCESSOR);
            add(s + d.start(2), s + d.end(2), "include".equals(d.group(1)) ? LINK : VARIABLE);
            add(s + d.start(3), s + d.end(3), PREPROCESSOR);
            return true;
        }

        /**
         * Reads the lines of a verbatim block: directives as directives, callouts as markup, the rest in the
         * block's language, or plain when it has none this engine reads.
         *
         * @param from     the first line
         * @param to       the line after the last
         * @param name     the block's language, or {@code null}
         * @param callouts whether the block's lines can end in callouts
         */
        private void embed(int from, int to, String name, boolean callouts) {
            Tokenizer inner = resolve(name);
            StringBuilder content = new StringBuilder();
            List<int[]> places = new ArrayList<>();
            for (int k = from; k < to; k++) {
                String line = line(k);
                int s = starts[k];
                if (directive(line, s)) {
                    continue;
                }
                int keep = line.length();
                Matcher callout = callouts ? CALLOUTS.matcher(line) : null;
                if (callout != null && callout.find()) {
                    keep = callout.start();
                    int mark = keep;
                    while (mark < line.length() && Character.isWhitespace(line.charAt(mark))) {
                        mark++;
                    }
                    add(s + mark, s + line.stripTrailing().length(), MARKUP);
                }
                places.add(new int[] {content.length(), s});
                content.append(line, 0, keep).append('\n');
            }
            if (inner == null || places.isEmpty()) {
                return;
            }
            List<Token> found = inner instanceof AsciiDocTokenizer asciidoc
                    ? depth < MAX_DEPTH ? asciidoc.tokens(content, depth + 1) : List.of()
                    : inner.tokens(content);
            int place = 0;
            for (Token token : found) {
                while (place + 1 < places.size() && places.get(place + 1)[0] <= token.start()) {
                    place++;
                }
                out.add(token.shifted(places.get(place)[1] - places.get(place)[0]));
            }
        }

        /**
         * The tokenizer of a language a block names, with AsciiDoc and block notation read as this tokenizer
         * reads them, in its own notation.
         */
        private Tokenizer resolve(String name) {
            Tokenizer found = Tokenizers.forLanguage(name).orElse(null);
            if (found instanceof AsciiDocTokenizer) {
                return AsciiDocTokenizer.this;
            }
            if (found != null && BlockNotation.LANGUAGE.equals(found.language())) {
                return notationTokenizer;
            }
            return found;
        }

        /** Reads a block attribute line for what the next block is: a source block in a language, a literal. */
        private void attributes(String line) {
            String inner = line.substring(1, line.length() - 1);
            if (inner.startsWith("[")) {
                return;
            }
            String[] parts = inner.split(",", -1);
            String first = parts[0].strip();
            if (first.contains("=")) {
                return;
            }
            String name = first.split("[#.%]", 2)[0].strip().toLowerCase(Locale.ROOT);
            String second = parts.length > 1 ? unquote(parts[1].strip()) : null;
            boolean positional = second != null && !second.isEmpty() && !second.contains("=");
            if ("source".equals(name) || name.isEmpty() && first.isEmpty() && positional) {
                style = "source";
                language = positional ? second : sourceLanguage;
            } else if (!name.isEmpty()) {
                style = name;
                language = null;
            }
        }

        /** The language of a delimited verbatim block, from its delimiter and the attribute line above it. */
        private String verbatimLanguage(String delimiter, String fenceLanguage) {
            if (fenceLanguage != null) {
                return fenceLanguage.isEmpty() ? null : fenceLanguage;
            }
            if (notation.reads(style)) {
                return BlockNotation.LANGUAGE;
            }
            if ("source".equals(style)) {
                return language;
            }
            return switch (delimiter.charAt(0)) {
                case '+' -> style == null || "pass".equals(style) ? "xml" : null;
                case '-' -> style == null ? sourceLanguage : null;
                default -> null;
            };
        }

        private boolean verbatimStyle(String name) {
            return switch (name) {
                case "source", "listing", "literal", "pass" -> true;
                default -> false;
            };
        }

        /** The line that closes a delimited block, or the line count when nothing does. */
        private int close(int from, String delimiter) {
            for (int k = from; k < starts.length; k++) {
                if (line(k).stripTrailing().equals(delimiter)) {
                    return k;
                }
            }
            return starts.length;
        }

        /** The first blank line from a line on, or the line count. */
        private int paragraphEnd(int from) {
            int end = from;
            while (end < starts.length && !line(end).isBlank()) {
                end++;
            }
            return end;
        }

        private void clearBlock() {
            clearStyle();
            paragraph = false;
        }

        private void clearStyle() {
            style = null;
            language = null;
        }

        private void add(int start, int end, TokenKind kind) {
            if (end > start) {
                out.add(new Token(start, end, kind));
            }
        }
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"") || value.startsWith("'") && value.endsWith("'"))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }
}
