/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.linebreak;

import design.knowledge.stamp.adoc.dialect.InlineMarkup;
import design.knowledge.stamp.adoc.dialect.InlineMarkup.Element;
import design.knowledge.stamp.adoc.dialect.InlineMarkup.Span;
import design.knowledge.stamp.adoc.dialect.Segmenter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The one form of semantic line breaks for a passage of AsciiDoc prose: the text of a paragraph, of a list item, or
 * of an admonition (design-2026-12-04-semantic-line-breaks, ruled by KEC on 2026-12-04). Each line is one conceptual
 * chunk, so that the history of a line is the history of that chunk.
 *
 * <ol>
 * <li>Each sentence starts a line.</li>
 * <li>A line ends after every comma, semicolon, colon and dash, whatever the length of the sentence. A piece of one
 * word joins its neighbour, and the comma between the day and the year of a date ends no line.</li>
 * <li>A line ends before each of the {@link #LINE_WORDS}.</li>
 * <li>A piece still longer than {@link #MEASURE} columns breaks before a word: the last connecting word in the second
 * half of the line, else the last word that fits, and never so that fewer than {@value #SHORTEST} characters are left
 * on a line.</li>
 * <li>A footnote stays where it is, and its text is broken by the same rules. A hidden index term that stands between
 * spaces has a line of its own. A hard line break stays.</li>
 * <li>No line ends inside inline code, a link, a cross reference, an attribute reference, a superscript or subscript,
 * or square brackets other than a footnote's, and no line ends in a lone {@code +}.</li>
 * <li>No line begins with a mark that AsciiDoc reads as structure.</li>
 * </ol>
 *
 * <p>The lines depend on the passage's words alone: every line end inside the passage is the form's, and a line end
 * the rules do not call for is removed. So laying out lines already in the form gives the same lines.
 */
public final class OneForm {

    /** The column past which a piece with no mark or listed word left is broken at a word. */
    public static final int MEASURE = 72;

    /** The fewest characters a break at a word may leave on a line. */
    public static final int SHORTEST = 15;

    /** The words a line ends before, always (KEC, 2026-12-04: "The word list is fine"). */
    public static final Set<String> LINE_WORDS = Set.of("and", "or", "nor", "with", "without", "but", "because",
            "although", "though", "unless", "until", "whereas", "while", "if", "when", "where", "whether", "rather",
            "which", "who", "whose");

    /** Words that begin a phrase: a break at a word prefers to come before one, in the second half of the line. */
    private static final Set<String> CONNECTING_WORDS = Set.of("that", "across", "before", "after", "through", "into",
            "between", "under", "against");

    private static final Set<String> CONJUNCTIONS = Set.of("and", "but", "or", "nor", "yet", "so");

    /** Titles from the Maven tool's list: with a period and then a capital they end no sentence. */
    private static final Set<String> TITLES = Set.of("Prof", "Rev", "Gen", "Gov", "Rep", "Sen", "Sgt", "Cpl", "Pvt",
            "Capt", "Lt", "Col", "Maj", "Cmdr", "Adm", "Pres", "Dr", "Mr", "Mrs", "Ms", "St");

    private static final Set<String> ABBREVIATIONS = Set.of("e.g", "i.e", "etc", "vs", "cf", "no", "fig", "al",
            "approx", "ca", "jr", "sr", "inc", "ltd", "co", "p", "pp", "vol", "ed", "eds", "ch", "sec");

    /** An abbreviation with periods inside it, such as U.S., U.S.C. or a.m., at the end of a sentence's text. */
    private static final Pattern DOTTED = Pattern.compile("(?:^|[\\s(\\[\"“])(?:[A-Za-z]\\.){2,}$");

    private static final String CLOSERS = ")\"'”’*_`";

    /** What a line of a paragraph must not begin with, because AsciiDoc would read it as structure. */
    static final Pattern STRUCTURE = Pattern.compile("^(=+\\s|[*-]+\\s|\\.+\\s|\\d+\\.\\s|\\||//|\\[.*\\]$|\\+$"
            + "|(NOTE|TIP|WARNING|IMPORTANT|CAUTION):\\s|-{4,}|\\.{4,}|={4,}|_{4,}|\\*{4,}|--$|\\.[^\\s.]"
            + "|[A-Za-z]\\.\\s|[IVXLCDMivxlcdm]+\\)\\s).*");

    /** A line a parser would read as a description list term. */
    static final Pattern DESCRIPTION = Pattern.compile("^(?!\\s)(?![a-z]+::)(.+?)(::+)(?:\\s+(.*))?$");

    /** Elements no line may end inside. */
    private static final Set<Element> ATOMIC = Set.of(Element.MONOSPACE, Element.CROSS_REFERENCE, Element.LINK,
            Element.INDEX_TERM, Element.ANCHOR, Element.ATTRIBUTE_REFERENCE, Element.SUPERSCRIPT, Element.SUBSCRIPT);

    private OneForm() {
    }

    /**
     * Lays out the text of one passage in the form.
     *
     * @param passage the passage's text, as it is in the source: its lines joined, markup included, without a list
     *                marker or an admonition label
     * @return its lines in the form, with no indentation; a hard line break ends its line with {@code " +"}
     */
    public static List<String> lines(String passage) {
        String text = Segmenter.normalize(passage);
        List<Span> spans = InlineMarkup.parse(text);
        boolean[] atomic = atomic(text, spans);
        List<Span> notes = new ArrayList<>();
        collect(spans, Element.FOOTNOTE, notes);
        List<Span> hidden = new ArrayList<>();
        for (Span span : spans) {
            if (span.element() == Element.INDEX_TERM && "no".equals(span.attributes().get("shown"))) {
                hidden.add(span);
            }
        }
        List<String> out = new ArrayList<>();
        for (int[] range : sentences(text, spans)) {
            int start = range[0];
            for (Span term : hidden) {
                if (term.start() < start || term.end() > range[1]) {
                    continue;
                }
                boolean spaceBefore = term.start() == start || text.charAt(term.start() - 1) == ' ';
                boolean spaceAfter = term.end() == range[1] || text.charAt(term.end()) == ' ';
                if (!spaceBefore || !spaceAfter) {
                    continue;
                }
                if (term.start() - 1 > start) {
                    out.addAll(sentence(text, start, term.start() - 1, atomic, notes));
                }
                out.add(text.substring(term.start(), term.end()));
                start = Math.min(range[1], term.end() + 1);
            }
            if (start < range[1]) {
                out.addAll(sentence(text, start, range[1], atomic, notes));
            }
        }
        return guard(out);
    }

    /**
     * Joins a line that would begin as structure onto the line before it.
     *
     * @param lines the lines of a passage
     * @return the lines, none of which but the first begins with a mark AsciiDoc reads as structure
     */
    static List<String> guard(List<String> lines) {
        List<String> out = new ArrayList<>(lines);
        for (int i = 1; i < out.size(); i++) {
            String line = out.get(i);
            if (STRUCTURE.matcher(line).matches() || DESCRIPTION.matcher(line).matches()) {
                out.set(i - 1, out.get(i - 1) + " " + line);
                out.remove(i);
                i--;
            }
        }
        return out;
    }

    // ── sentences ─────────────────────────────────────────────────────────────

    /**
     * Where the sentences of a text are: Komet's sentence ends ({@link Segmenter#sentences}), with three repairs. An
     * abbreviation with periods inside it or a title ends no sentence; a footnote after a space does not join two
     * sentences; and the {@code +} of a hard line break after a sentence's end stays with that sentence.
     */
    static List<int[]> sentences(String text, List<Span> spans) {
        List<int[]> merged = new ArrayList<>();
        for (int[] range : Segmenter.sentences(text)) {
            if (!merged.isEmpty()) {
                int[] before = merged.getLast();
                String head = text.substring(before[0], before[1]);
                String last = head.substring(Math.max(head.lastIndexOf(' '), head.lastIndexOf('\n')) + 1);
                boolean title = last.endsWith(".")
                        && TITLES.contains(last.substring(0, last.length() - 1).replaceAll("^[(\\[\"“]+", ""));
                if (DOTTED.matcher(head).find() || title) {
                    before[1] = range[1];
                    continue;
                }
            }
            merged.add(new int[] {range[0], range[1]});
        }
        for (int k = 1; k < merged.size(); k++) {
            int[] range = merged.get(k);
            if (text.charAt(range[0]) == '+' && range[0] + 1 < text.length() && text.charAt(range[0] + 1) == '\n') {
                merged.get(k - 1)[1] = range[0] + 1;
                range[0] = Math.min(range[1], range[0] + 2);
            }
        }
        merged.removeIf(range -> range[0] >= range[1]);
        List<int[]> out = new ArrayList<>();
        for (int[] range : merged) {
            int start = range[0];
            for (Span span : spans) {
                if (span.element() != Element.FOOTNOTE || span.start() <= start || span.end() >= range[1]) {
                    continue;
                }
                int before = span.start() - 1;
                if (before <= start || text.charAt(before) != ' ') {
                    continue;
                }
                int mark = before - 1;
                while (mark > start && CLOSERS.indexOf(text.charAt(mark)) >= 0) {
                    mark--;
                }
                char c = text.charAt(mark);
                int after = span.end();
                if ((c == '.' || c == '?' || c == '!') && after + 1 < range[1] && text.charAt(after) == ' '
                        && !Character.isLowerCase(text.charAt(after + 1))) {
                    out.add(new int[] {start, after});
                    start = after + 1;
                }
            }
            out.add(new int[] {start, range[1]});
        }
        return out;
    }

    /** One sentence's lines: each stretch between hard line breaks is cut into chunks. */
    private static List<String> sentence(String text, int from, int to, boolean[] atomic, List<Span> notes) {
        List<String> lines = new ArrayList<>();
        int start = from;
        for (int i = from; i <= to; i++) {
            if (i == to || text.charAt(i) == '\n') {
                if (i > start) {
                    lines.addAll(chunks(text, start, i, atomic, notes));
                }
                start = i + 1;
            }
        }
        return lines;
    }

    // ── chunks ────────────────────────────────────────────────────────────────

    /**
     * A stretch's chunks, one to a line: a line ends after every mark and before every listed word; a piece of one
     * word joins its neighbour; a piece still past the measure is broken at a word.
     */
    private static List<String> chunks(String text, int from, int to, boolean[] atomic, List<Span> notes) {
        List<int[]> pieces = new ArrayList<>();
        int start = from;
        for (int i = from + 1; i < to - 1; i++) {
            if (text.charAt(i) != ' ' || atomic[i]) {
                continue;
            }
            int level = level(text, from, i, to, notes);
            boolean ends = level >= 1 && level <= 3;
            if (!ends && level >= 4) {
                ends = LINE_WORDS.contains(nextWord(text, i, to));
            }
            if (ends) {
                pieces.add(new int[] {start, i});
                start = i + 1;
            }
        }
        pieces.add(new int[] {start, to});
        List<int[]> kept = new ArrayList<>();
        for (int k = 0; k < pieces.size(); k++) {
            int[] piece = pieces.get(k);
            boolean oneWord = text.substring(piece[0], piece[1]).indexOf(' ') < 0;
            if (oneWord && k + 1 < pieces.size()) {
                pieces.get(k + 1)[0] = piece[0];
            } else if (oneWord && !kept.isEmpty()) {
                kept.getLast()[1] = piece[1];
            } else {
                kept.add(piece);
            }
        }
        List<String> lines = new ArrayList<>();
        for (int[] piece : kept) {
            if (piece[1] - piece[0] > MEASURE) {
                fill(text, piece[0], piece[1], atomic, lines);
            } else {
                lines.add(text.substring(piece[0], piece[1]));
            }
        }
        return lines;
    }

    private static String nextWord(String text, int space, int to) {
        int end = text.indexOf(' ', space + 1);
        return text.substring(space + 1, end < 0 || end > to ? to : end);
    }

    /**
     * What a line end at the space at {@code i} would be: 1 after a semicolon, a colon, a dash, a sentence end inside
     * a footnote, or beside a footnote that stands between spaces; 2 after a comma before a conjunction; 3 after any
     * other comma; 4 before a connecting word; 5 between two other words; 0 where no line may end.
     */
    static int level(String text, int from, int i, int to, List<Span> notes) {
        int tokenStart = text.lastIndexOf(' ', i - 1) + 1;
        String token = text.substring(Math.max(tokenStart, from), i);
        String next = nextWord(text, i, to);
        if (token.equals("+") || next.equals("+") || token.isEmpty() || next.isEmpty()) {
            return 0;
        }
        for (Span note : notes) {
            if (note.start() == i + 1 || note.end() == i) {
                return 1;
            }
        }
        if (token.equals("—") || token.equals("--") || token.equals("–")) {
            return 1;
        }
        int m = token.length() - 1;
        while (m > 0 && CLOSERS.indexOf(token.charAt(m)) >= 0) {
            m--;
        }
        char mark = token.charAt(m);
        char before = m > 0 ? token.charAt(m - 1) : ' ';
        if (mark == ';' || mark == '—') {
            return 1;
        }
        if (mark == ':' && !Character.isDigit(before) && before != ':' && !next.startsWith("/")) {
            return 1;
        }
        if ((mark == '.' || mark == '?' || mark == '!') && m > 0 && Character.isUpperCase(next.charAt(0))
                && !Character.isDigit(before) && !(mark == '.' && abbreviation(token.substring(0, m)))) {
            return 1;
        }
        if (mark == ',') {
            if (token.matches("\\d{1,2},") && next.matches("\\d{4}\\W*")) {
                return 0;
            }
            return CONJUNCTIONS.contains(next.replaceAll("\\W+$", "")) ? 2 : 3;
        }
        return LINE_WORDS.contains(next) || CONNECTING_WORDS.contains(next) ? 4 : 5;
    }

    private static boolean abbreviation(String word) {
        String w = word.replaceAll("^[(\\[\"“]+", "");
        return TITLES.contains(w) || w.matches("(?:[A-Za-z]\\.)*[A-Za-z]") || ABBREVIATIONS.contains(w.toLowerCase());
    }

    /**
     * Breaks a piece longer than the measure at words: before the last connecting word in the second half of the
     * line, else before the last word that fits; a break that would leave fewer than {@link #SHORTEST} characters on
     * either side is not made, and the line stays long.
     */
    private static void fill(String text, int from, int to, boolean[] atomic, List<String> out) {
        int start = from;
        while (to - start > MEASURE) {
            int word = -1;
            int connecting = -1;
            int beyond = -1;
            for (int i = start + 1; i < to - 1; i++) {
                if (text.charAt(i) != ' ' || atomic[i]) {
                    continue;
                }
                int level = level(text, start, i, to, List.of());
                if (level == 0) {
                    continue;
                }
                if (i - start <= MEASURE) {
                    word = i;
                    if (level == 4 && i - start > MEASURE / 2) {
                        connecting = i;
                    }
                } else {
                    beyond = i;
                    break;
                }
            }
            int best = connecting >= 0 ? connecting : word >= 0 ? word : beyond;
            if (best >= 0 && best == connecting && to - best - 1 < SHORTEST && word > connecting
                    && to - word - 1 >= SHORTEST) {
                best = word;
            }
            if (best < 0 || to - best - 1 < SHORTEST || best - start < SHORTEST) {
                break;
            }
            out.add(text.substring(start, best));
            start = best + 1;
        }
        out.add(text.substring(start, to));
    }

    /**
     * Where no line may end: inside an atomic element, or inside square brackets other than a footnote's.
     */
    private static boolean[] atomic(String text, List<Span> spans) {
        boolean[] atomic = new boolean[text.length() + 1];
        mark(spans, atomic);
        List<Span> notes = new ArrayList<>();
        collect(spans, Element.FOOTNOTE, notes);
        Set<Integer> noteOpens = new HashSet<>();
        for (Span note : notes) {
            noteOpens.add(text.indexOf('[', note.start()));
        }
        Deque<Boolean> open = new ArrayDeque<>();
        int plain = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '[') {
                boolean note = noteOpens.contains(i);
                open.push(note);
                if (!note) {
                    plain++;
                }
            } else if (c == ']' && !open.isEmpty()) {
                if (!open.pop()) {
                    plain--;
                }
            } else if (plain > 0) {
                atomic[i] = true;
            }
        }
        return atomic;
    }

    private static void mark(List<Span> spans, boolean[] atomic) {
        for (Span span : spans) {
            if (ATOMIC.contains(span.element())) {
                for (int i = span.start(); i < span.end(); i++) {
                    atomic[i] = true;
                }
            } else {
                mark(span.children(), atomic);
            }
        }
    }

    private static void collect(List<Span> spans, Element element, List<Span> into) {
        for (Span span : spans) {
            if (span.element() == element) {
                into.add(span);
            }
            collect(span.children(), element, into);
        }
    }
}
