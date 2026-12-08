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

import java.util.Locale;

/**
 * What a stretch of source is, and how it is drawn. The palette follows the GitHub-like one that CodeRay gave
 * the HTML of IKE documents before this engine, so a listing keeps its look in the HTML and Komet draws a
 * document's text in the same colors.
 */
public enum TokenKind {

    /** A comment. */
    COMMENT(TokenStyle.color("#999988").inItalic()),
    /** A reserved word of the language. */
    KEYWORD(TokenStyle.color("#000000").inBold()),
    /** The name of a type. */
    TYPE(TokenStyle.color("#445588")),
    /** A string or character literal. */
    STRING(TokenStyle.color("#dd1144")),
    /** A number. */
    NUMBER(TokenStyle.color("#009999")),
    /** A constant: true, false, null, a date literal. */
    CONSTANT(TokenStyle.color("#008080")),
    /** An annotation, a decorator, or the attribute line of an AsciiDoc block. */
    ANNOTATION(TokenStyle.color("#555599")),
    /** The name of a function where it is defined. */
    FUNCTION(TokenStyle.color("#990000").inBold()),
    /** A variable or an attribute reference. */
    VARIABLE(TokenStyle.color("#336699")),
    /** A built-in command, function or macro. */
    BUILTIN(TokenStyle.color("#0086b3")),
    /** A markup tag. */
    TAG(TokenStyle.color("#008080")),
    /** The name of a markup attribute or a style property. */
    ATTRIBUTE_NAME(TokenStyle.color("#000080")),
    /** The value of a markup attribute. */
    ATTRIBUTE_VALUE(TokenStyle.color("#dd1144")),
    /** A key of a mapping: a YAML or JSON key, a property name, a document attribute's name. */
    KEY(TokenStyle.color("#880088")),
    /** A preprocessor directive, a processing instruction or a document type. */
    PREPROCESSOR(TokenStyle.color("#557799")),
    /** An escape or a character entity. */
    ESCAPE(TokenStyle.color("#880000")),
    /** A shell prompt. */
    PROMPT(TokenStyle.color("#666666").inBold()),
    /** A line a diff adds. */
    INSERTED(new TokenStyle(null, false, false, "#ddffdd")),
    /** A line a diff removes. */
    DELETED(new TokenStyle(null, false, false, "#ffdddd")),
    /** A diff's file and hunk headers. */
    META(TokenStyle.color("#6f42c1").inBold()),
    /** A section title. */
    HEADING(TokenStyle.color("#000080").inBold()),
    /** A block title. */
    TITLE(TokenStyle.color("#000080").inItalic()),
    /** Markup that frames text: a block delimiter, a list marker, a table cell separator. */
    MARKUP(TokenStyle.color("#795da3")),
    /** A link or a cross reference. */
    LINK(TokenStyle.color("#0969da")),
    /** Strong text. */
    STRONG(new TokenStyle(null, true, false, null)),
    /** Emphasized text. */
    EMPHASIS(new TokenStyle(null, false, true, null)),
    /** Inline code. */
    MONO(TokenStyle.color("#b12146")),
    /** Marked text. */
    MARK(new TokenStyle(null, false, false, "#fff3a3"));

    private final TokenStyle style;

    TokenKind(TokenStyle style) {
        this.style = style;
    }

    /** @return how this kind is drawn */
    public TokenStyle style() {
        return style;
    }

    /** @return the CSS class of this kind's spans: {@code tk-} and the kind's name, as {@code tk-attribute-name} */
    public String cssClass() {
        return "tk-" + name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
