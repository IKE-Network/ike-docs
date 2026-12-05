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

import design.knowledge.stamp.adoc.dialect.Block;
import design.knowledge.stamp.adoc.dialect.Document;
import design.knowledge.stamp.adoc.dialect.Flow;
import design.knowledge.stamp.adoc.dialect.Flows;
import design.knowledge.stamp.adoc.dialect.IkeDialectParser;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Puts a whole document's prose in the {@link OneForm one form}, and leaves every other line as it is.
 *
 * <p>A passage is changed only when all of these hold.
 * <ul>
 * <li>The {@link ProseAuthority authority} names it as prose, and its text is the file's lines from its first line on.</li>
 * <li>Komet's reader takes the same lines for one passage of prose: a paragraph, a list item or an admonition, outside
 * any block whose style makes its content something other than prose (a listing, a literal, a verse, a passthrough, a
 * structured block such as an ANF statement, a table), and not a reference entry or a literal paragraph. Komet's
 * reader gives what the authority cannot: where the passage ends and where its inline elements are.</li>
 * <li>Its new lines leave the document's blocks as they were.</li>
 * <li>The authority sees the document the same after the change as before it.</li>
 * </ul>
 * A passage that fails one of these is left as it is and counted.
 */
public final class DocumentForm {

    private static final Pattern NOT_PROSE = Pattern.compile(
            "hardbreaks|verse|literal|listing|source|pass|stem|latexmath|asciimath");
    private static final Pattern ITEM_LINE = Pattern.compile("^([*-]+|\\.+)\\s.*");

    private DocumentForm() {
    }

    /**
     * One passage the form changed.
     *
     * @param first  its first line, 1-based, in the document as it was
     * @param last   its last line
     * @param before its lines as they were
     * @param after  its lines in the form
     */
    public record Change(int first, int last, List<String> before, List<String> after) { }

    /**
     * What putting a document in the form did.
     *
     * @param lines         the document's lines afterwards
     * @param changes       the passages changed
     * @param passages      the passages of prose the form was applied to
     * @param alreadyInForm of those, the ones already in the form
     * @param unconfirmed   passages Komet's reader takes that the authority does not confirm, left alone
     * @param refused       passages whose new lines would have changed the document's blocks, left alone
     * @param givenBack     passages after whose change the authority saw the document differently, left alone
     */
    public record Result(List<String> lines, List<Change> changes, int passages, int alreadyInForm, int unconfirmed,
                         int refused, int givenBack) {

        /** @return whether the document changed */
        public boolean changed() {
            return !changes.isEmpty();
        }
    }

    /**
     * Puts a document's prose in the form.
     *
     * @param lines     the document's lines, line 1 first
     * @param authority the authority on what is prose and on what a reader sees
     * @return the document's lines afterwards, with what was done
     */
    public static Result apply(List<String> lines, ProseAuthority authority) {
        Map<Integer, Integer> confirmed = authority.prose(lines);
        Document document = IkeDialectParser.parse(lines);
        Map<Block, Block> parents = new IdentityHashMap<>();
        parents(document.root(), parents);
        boolean hardbreaks = document.attributes().containsKey("hardbreaks-option")
                || document.attributes().containsKey("hardbreaks");
        List<Change> changes = new ArrayList<>();
        int next = 1;
        int passages = 0;
        int alreadyInForm = 0;
        int unconfirmed = 0;
        for (Flow flow : Flows.of(document)) {
            if (flow.kind() != Flow.Kind.TEXT || hardbreaks || !prose(flow.block(), parents) || !whole(flow, lines)) {
                continue;
            }
            int first = flow.parts().getFirst().line();
            int last = flow.parts().getLast().line();
            int markerEnd = flow.parts().getFirst().from();
            String opening = lines.get(first - 1).substring(markerEnd);
            if (first < next || (markerEnd == 0 && !opening.isEmpty() && Character.isWhitespace(opening.charAt(0)))
                    || opening.startsWith("[[[")) {
                continue;
            }
            List<String> old = lines.subList(first - 1, last);
            String indent = indent(old);
            if (indent == null) {
                continue;
            }
            if (!Integer.valueOf(old.size()).equals(confirmed.get(first))) {
                unconfirmed++;
                continue;
            }
            String marker = lines.get(first - 1).substring(0, markerEnd);
            List<String> made = OneForm.lines(flow.text());
            for (int i = 0; i < made.size(); i++) {
                made.set(i, (i == 0 ? marker : indent) + made.get(i));
            }
            passages++;
            if (made.equals(old)) {
                alreadyInForm++;
            } else {
                changes.add(new Change(first, last, List.copyOf(old), List.copyOf(made)));
            }
            next = last + 1;
        }

        // the new lines must leave the blocks as they were: a passage that would change them is left alone
        List<Block.Kind> kinds = kinds(document);
        int refused = 0;
        if (!kinds(IkeDialectParser.parse(applied(lines, changes))).equals(kinds)) {
            List<Change> accepted = new ArrayList<>();
            for (Change change : changes) {
                accepted.add(change);
                if (!kinds(IkeDialectParser.parse(applied(lines, accepted))).equals(kinds)) {
                    accepted.removeLast();
                    refused++;
                }
            }
            changes = accepted;
        }

        // the authority judges what a reader sees: a change after which it sees otherwise is given back
        int givenBack = 0;
        List<String> result = applied(lines, changes);
        if (!changes.isEmpty() && !authority.rendersSame(lines, result)) {
            List<Change> kept = new ArrayList<>();
            for (Change change : changes) {
                if (authority.rendersSame(lines, applied(lines, List.of(change)))) {
                    kept.add(change);
                } else {
                    givenBack++;
                }
            }
            result = applied(lines, kept);
            if (!authority.rendersSame(lines, result)) {
                givenBack += kept.size();
                kept = List.of();
                result = new ArrayList<>(lines);
            }
            changes = kept;
        }
        return new Result(List.copyOf(result), List.copyOf(changes), passages, alreadyInForm, unconfirmed, refused,
                givenBack);
    }

    /**
     * The indentation every line of a passage after its first has, or null when the passage is not one this form
     * lays out: its lines have several indentations, or one of them a parser would read as a list item or a term.
     */
    private static String indent(List<String> old) {
        if (old.size() < 2) {
            return "";
        }
        String second = old.get(1);
        String indent = second.substring(0, second.length() - second.stripLeading().length());
        for (String line : old.subList(1, old.size())) {
            String stripped = line.strip();
            if (!line.startsWith(indent)
                    || (line.length() > indent.length() && Character.isWhitespace(line.charAt(indent.length())))
                    || ITEM_LINE.matcher(stripped).matches() || OneForm.DESCRIPTION.matcher(stripped).matches()) {
                return null;
            }
        }
        return indent;
    }

    /** Whether a block's text is prose: a paragraph, list item or admonition, inside no block whose style makes it other. */
    private static boolean prose(Block block, Map<Block, Block> parents) {
        if (block.kind() != Block.Kind.PARAGRAPH && block.kind() != Block.Kind.LIST_ITEM
                && block.kind() != Block.Kind.ADMONITION) {
            return false;
        }
        for (Block b = block; b != null; b = parents.get(b)) {
            String parameters = b.parameters() == null ? "" : b.parameters();
            if (NOT_PROSE.matcher(parameters).find() || (b.kind() == Block.Kind.OPEN && !parameters.isBlank())
                    || b.kind() == Block.Kind.TABLE || b.kind() == Block.Kind.TABLE_CELL
                    || b.kind() == Block.Kind.BIBLIOGRAPHY_ENTRY) {
                return false;
            }
        }
        return true;
    }

    /** Whether a flow is whole lines, one after another. */
    private static boolean whole(Flow flow, List<String> lines) {
        int previous = -1;
        for (int k = 0; k < flow.parts().size(); k++) {
            Flow.Part part = flow.parts().get(k);
            String line = lines.get(part.line() - 1);
            if (part.to() != line.length() || (k > 0 && (part.from() != 0 || part.line() != previous + 1))) {
                return false;
            }
            previous = part.line();
        }
        return true;
    }

    private static void parents(Block block, Map<Block, Block> into) {
        for (Block child : block.children()) {
            into.put(child, block);
            parents(child, into);
        }
    }

    private static List<Block.Kind> kinds(Document document) {
        return document.blocks().stream().map(Block::kind).toList();
    }

    /** The document's lines with these changes made; the changes are in document order and do not overlap. */
    static List<String> applied(List<String> lines, List<Change> changes) {
        List<String> out = new ArrayList<>();
        int next = 1;
        for (Change change : changes) {
            for (int i = next; i < change.first(); i++) {
                out.add(lines.get(i - 1));
            }
            out.addAll(change.after());
            next = change.last() + 1;
        }
        for (int i = next; i <= lines.size(); i++) {
            out.add(lines.get(i - 1));
        }
        return out;
    }
}
