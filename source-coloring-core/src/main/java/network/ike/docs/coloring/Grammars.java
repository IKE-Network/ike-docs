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

import static network.ike.docs.coloring.TokenKind.ANNOTATION;
import static network.ike.docs.coloring.TokenKind.ATTRIBUTE_NAME;
import static network.ike.docs.coloring.TokenKind.ATTRIBUTE_VALUE;
import static network.ike.docs.coloring.TokenKind.BUILTIN;
import static network.ike.docs.coloring.TokenKind.COMMENT;
import static network.ike.docs.coloring.TokenKind.CONSTANT;
import static network.ike.docs.coloring.TokenKind.DELETED;
import static network.ike.docs.coloring.TokenKind.EMPHASIS;
import static network.ike.docs.coloring.TokenKind.ESCAPE;
import static network.ike.docs.coloring.TokenKind.FUNCTION;
import static network.ike.docs.coloring.TokenKind.HEADING;
import static network.ike.docs.coloring.TokenKind.INSERTED;
import static network.ike.docs.coloring.TokenKind.KEY;
import static network.ike.docs.coloring.TokenKind.KEYWORD;
import static network.ike.docs.coloring.TokenKind.LINK;
import static network.ike.docs.coloring.TokenKind.MARKUP;
import static network.ike.docs.coloring.TokenKind.META;
import static network.ike.docs.coloring.TokenKind.NUMBER;
import static network.ike.docs.coloring.TokenKind.PREPROCESSOR;
import static network.ike.docs.coloring.TokenKind.PROMPT;
import static network.ike.docs.coloring.TokenKind.STRING;
import static network.ike.docs.coloring.TokenKind.TAG;
import static network.ike.docs.coloring.TokenKind.TYPE;
import static network.ike.docs.coloring.TokenKind.VARIABLE;

/**
 * The rule tables of the languages IKE documents write source blocks in. Each table colors what a reader
 * looks for first, comments, strings, keywords and names, and leaves the rest plain; none tries to be a
 * parser.
 */
final class Grammars {

    private Grammars() {
    }

    /** A number as C-like languages write one. */
    private static final String C_NUMBER = "(?<![\\w.])(?:0[xX][0-9a-fA-F_]+|0[bB][01_]+"
            + "|(?:\\d[\\d_]*(?:\\.\\d[\\d_]*)?|\\.\\d[\\d_]*)(?:[eE][+-]?\\d+)?)[lLfFdD]?\\b";
    /** A string in double quotes on one line, with backslash escapes. */
    private static final String DQ_STRING = "\"(?:[^\"\\\\\\n]|\\\\.)*\"";
    /** A string in single quotes on one line, with backslash escapes. */
    private static final String SQ_STRING = "'(?:[^'\\\\\\n]|\\\\.)*'";

    static Tokenizer java() {
        Words words = Words.matchingCase()
                .add(KEYWORD, "abstract assert break case catch class continue default do else enum extends final"
                        + " finally for if implements import instanceof interface native new package permits private"
                        + " protected public record return sealed static strictfp super switch synchronized this throw"
                        + " throws transient try var void volatile while yield"
                        + " boolean byte char short int long float double")
                .add(CONSTANT, "true false null")
                .otherwise(Words::capitalizedAsType)
                .build();
        return RuleLexer.builder("java")
                .rule("[ \\t]+", null)
                .rule("//[^\\n]*", COMMENT)
                .push("/\\*", COMMENT, "comment")
                .push("\"\"\"", STRING, "text-block")
                .rule(DQ_STRING, STRING)
                .rule(SQ_STRING, STRING)
                .rule("@(?!interface\\b)[A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)*", ANNOTATION)
                .words("[A-Za-z_$][\\w$]*", words)
                .rule(C_NUMBER, NUMBER)
                .state("comment", COMMENT)
                .pop("\\*/", COMMENT)
                .rule("[^*]+", COMMENT)
                .state("text-block", STRING)
                .rule("\\\\.", STRING)
                .pop("\"\"\"", STRING)
                .rule("[^\"\\\\]+", STRING)
                .build();
    }

    static Tokenizer shell() {
        Words words = Words.matchingCase()
                .add(KEYWORD, "if then else elif fi for while until do done case esac in function select return"
                        + " local export readonly declare typeset unset")
                .build();
        String builtins = "echo|cd|pwd|source|alias|printf|read|set|shift|test|exit|eval|exec|trap|wait|kill|ulimit|umask";
        return RuleLexer.builder("shell")
                .rule("^[ \\t]*[$%](?=[ \\t])", PROMPT)
                .groups("(?:^|(?<=[$%][ \\t])|(?<=[;&|(]))[ \\t]*(" + builtins + ")(?![\\w-])", null, TokenKind.BUILTIN)
                .rule("[ \\t]+", null)
                .rule("(?:^|(?<=[\\s;&|(]))#[^\\n]*", COMMENT)
                .push("\"", STRING, "double-quoted")
                .rule("'[^']*'", STRING)
                .rule("\\\\.", null)
                .rule("\\$\\{[^}\\n]*\\}|\\$[A-Za-z_]\\w*|\\$[0-9@#?$!*-]", VARIABLE)
                .words("[A-Za-z_][\\w]*(?![\\w./=-])", words)
                .rule("[^\\s\"'$#\\\\;&|()]+", null)
                .state("double-quoted", STRING)
                .rule("\\\\.", STRING)
                .rule("\\$\\{[^}\\n]*\\}|\\$[A-Za-z_]\\w*|\\$[0-9@#?$!*-]", VARIABLE)
                .pop("\"", STRING)
                .rule("[^\"\\\\$]+", STRING)
                .build();
    }

    static Tokenizer cql() {
        Words words = Words.matchingCase()
                .add(KEYWORD, "library version using include called codesystem codesystems valueset code concept"
                        + " parameter default context define function returns fluent private public external display"
                        + " from where return sort by asc ascending desc descending let with without such that and or"
                        + " xor not implies is as in contains properly includes included during before after starts"
                        + " ends occurs same between exists distinct flatten expand collapse union intersect except if"
                        + " then else case when end of to start width size point day days week weeks month months year"
                        + " years hour hours minute minutes second seconds millisecond milliseconds all any on within"
                        + " less more than overlaps meets convert cast minimum maximum singleton predecessor successor")
                .add(CONSTANT, "true false null")
                .otherwise(Words::capitalizedAsType)
                .build();
        return RuleLexer.builder("cql")
                .groups("^([ \\t]*define[ \\t]+(?:(?:private|public|fluent)[ \\t]+)*(?:function[ \\t]+)?)"
                        + "(\"(?:[^\"\\\\\\n]|\\\\.)*\"|[A-Za-z_]\\w*)", null, KEYWORD, FUNCTION)
                .rule("[ \\t]+", null)
                .rule("//[^\\n]*", COMMENT)
                .push("/\\*", COMMENT, "comment")
                .rule(SQ_STRING, STRING)
                .rule(DQ_STRING, VARIABLE)
                .rule("`(?:[^`\\\\\\n]|\\\\.)*`", VARIABLE)
                .rule("@\\d{4}(?:-\\d{2}(?:-\\d{2})?)?(?:T[\\d:.]*(?:Z|[+-]\\d{2}:\\d{2})?)?|@T[\\d:.]+", CONSTANT)
                .words("[A-Za-z_]\\w*", words)
                .rule(C_NUMBER, NUMBER)
                .state("comment", COMMENT)
                .pop("\\*/", COMMENT)
                .rule("[^*]+", COMMENT)
                .build();
    }

    static Tokenizer xml() {
        return RuleLexer.builder("xml")
                .push("<!--", COMMENT, "comment")
                .push("<!\\[CDATA\\[", PREPROCESSOR, "cdata")
                .rule("<\\?[\\s\\S]*?\\?>", PREPROCESSOR)
                .rule("<!(?i:DOCTYPE|ENTITY|ELEMENT|ATTLIST)[^>]*>", PREPROCESSOR)
                .push("</?[A-Za-z_][\\w:.-]*", TAG, "tag")
                .rule("&(?:#\\d+|#x[0-9a-fA-F]+|[A-Za-z]\\w*);", ESCAPE)
                .rule("[^<&]+", null)
                .state("comment", COMMENT)
                .pop("-->", COMMENT)
                .rule("[^-]+", COMMENT)
                .state("cdata", null)
                .pop("\\]\\]>", PREPROCESSOR)
                .rule("[^\\]]+", null)
                .state("tag", null)
                .pop("/?>", TAG)
                .rule("\\s+", null)
                .rule("[A-Za-z_:][\\w:.-]*", ATTRIBUTE_NAME)
                .rule("\"[^\"]*\"|'[^']*'", ATTRIBUTE_VALUE)
                .build();
    }

    static Tokenizer yaml() {
        String scalarEnd = "(?=[ \\t]*(?:#[^\\n]*)?$|[ \\t]*[,\\]}])";
        return RuleLexer.builder("yaml")
                .groups("^([ \\t]*(?:-[ \\t]+)*)(\"(?:[^\"\\\\\\n]|\\\\.)*\"|'(?:[^'\\n]|'')*'"
                        + "|[^\\s#'\"\\[\\]{},&*!|>%@`-][^#\\n]*?|-[^\\s#][^#\\n]*?)[ \\t]*:(?=[ \\t]|$)", null, null, KEY)
                .rule("[ \\t]+", null)
                .rule("(?:^|(?<=\\s))#[^\\n]*", COMMENT)
                .rule("^(?:---|\\.\\.\\.)(?=\\s|$)", PREPROCESSOR)
                .rule("\"(?:[^\"\\\\]|\\\\.)*\"", STRING)
                .rule("'(?:[^']|'')*'", STRING)
                .rule("(?<=[\\s\\[,{])[&*][\\w-]+", VARIABLE)
                .rule("(?<=[\\s\\[,{])!!?[\\w/.-]*", TYPE)
                .rule("(?<=[\\s\\[,{])(?:true|false|null|True|False|Null|TRUE|FALSE|NULL|~)" + scalarEnd, CONSTANT)
                .rule("(?<=[\\s\\[,{])[-+]?(?:\\d[\\d_]*(?:\\.\\d*)?(?:[eE][-+]?\\d+)?|0x[0-9a-fA-F]+|\\.inf|\\.nan)"
                        + scalarEnd, NUMBER)
                .rule("[^\\s#\"']+", null)
                .build();
    }

    static Tokenizer sql() {
        Words words = Words.ignoringCase()
                .add(KEYWORD, "select from where and or not is in exists between like ilike as join inner left right"
                        + " outer full cross natural on using group by order having limit offset fetch first next rows"
                        + " row only union all distinct intersect except insert into values update set delete merge"
                        + " create table index view materialized drop alter add column rename primary key foreign"
                        + " references constraint unique default check case when then else end with recursive"
                        + " returning asc desc nulls last if replace begin commit rollback transaction grant revoke"
                        + " schema database trigger function procedure language returns declare cascade restrict"
                        + " temporary temp sequence extension do loop return over partition window filter lateral any"
                        + " some to of for each execute")
                .add(CONSTANT, "true false null")
                .add(TYPE, "varchar char character text integer int bigint smallint tinyint boolean bool date time"
                        + " timestamp timestamptz numeric decimal real double precision serial bigserial uuid jsonb json"
                        + " bytea interval array float blob clob varying zone")
                .add(BUILTIN, "count sum avg min max coalesce nullif cast row_number rank dense_rank now current_date"
                        + " current_timestamp lower upper length substring trim concat string_agg array_agg"
                        + " jsonb_build_object json_build_object to_char extract greatest least")
                .build();
        return RuleLexer.builder("sql")
                .rule("[ \\t]+", null)
                .rule("--[^\\n]*", COMMENT)
                .push("/\\*", COMMENT, "comment")
                .rule("'(?:[^']|'')*'", STRING)
                .rule("\"(?:[^\"]|\"\")*\"", null)
                .rule("(?<!:):[A-Za-z_]\\w*|\\$\\d+", VARIABLE)
                .words("[A-Za-z_][\\w$]*", words)
                .rule(C_NUMBER, NUMBER)
                .state("comment", COMMENT)
                .pop("\\*/", COMMENT)
                .rule("[^*]+", COMMENT)
                .build();
    }

    static Tokenizer css() {
        String strings = DQ_STRING + "|" + SQ_STRING;
        return RuleLexer.builder("css")
                .rule("\\s+", null)
                .push("/\\*", COMMENT, "comment")
                .rule("@[\\w-]+", KEYWORD)
                .push("\\{", null, "block")
                .rule("\\.[A-Za-z_-][\\w-]*", TYPE)
                .rule("#[A-Za-z_-][\\w-]*", CONSTANT)
                .rule("::?[A-Za-z-]+", BUILTIN)
                .rule("\\[[^\\]\\n]*\\]", ATTRIBUTE_NAME)
                .rule(strings, STRING)
                .rule("[A-Za-z][\\w-]*", TAG)
                .state("block", null)
                .rule("\\s+", null)
                .push("/\\*", COMMENT, "comment")
                .pop("\\}", null)
                .push("\\{", null, "block")
                .rule("-?-?[A-Za-z_][\\w-]*(?=\\s*:)", ATTRIBUTE_NAME)
                .rule("!important", KEYWORD)
                .rule("--[\\w-]+", VARIABLE)
                .rule("#[0-9a-fA-F]{3,8}\\b", NUMBER)
                .rule("-?(?:\\d+\\.?\\d*|\\.\\d+)(?:%|[A-Za-z]+)?", NUMBER)
                .rule(strings, STRING)
                .rule("[A-Za-z_-][\\w-]*(?=\\()", BUILTIN)
                .rule("[A-Za-z_-][\\w-]*", null)
                .state("comment", COMMENT)
                .pop("\\*/", COMMENT)
                .rule("[^*]+", COMMENT)
                .build();
    }

    static Tokenizer python() {
        Words words = Words.matchingCase()
                .add(KEYWORD, "and as assert async await break class continue def del elif else except finally for"
                        + " from global if import in is lambda nonlocal not or pass raise return try while with yield")
                .add(CONSTANT, "True False None")
                .add(BUILTIN, "print len range open str int float list dict set tuple bool type isinstance super"
                        + " enumerate zip map filter sorted min max sum abs any all repr format iter next object property"
                        + " staticmethod classmethod self cls")
                .build();
        return RuleLexer.builder("python")
                .rule("[ \\t]+", null)
                .rule("#[^\\n]*", COMMENT)
                .push("(?<!\\w)(?i:[rbuf]{0,2})\"\"\"", STRING, "triple-double")
                .push("(?<!\\w)(?i:[rbuf]{0,2})'''", STRING, "triple-single")
                .rule("(?<!\\w)(?i:[rbuf]{0,2})" + DQ_STRING, STRING)
                .rule("(?<!\\w)(?i:[rbuf]{0,2})" + SQ_STRING, STRING)
                .rule("(?<![\\w)\\]])@[A-Za-z_][\\w.]*", ANNOTATION)
                .groups("\\b(def)[ \\t]+([A-Za-z_]\\w*)", null, KEYWORD, FUNCTION)
                .groups("\\b(class)[ \\t]+([A-Za-z_]\\w*)", null, KEYWORD, TYPE)
                .words("[A-Za-z_]\\w*", words)
                .rule(C_NUMBER, NUMBER)
                .state("triple-double", STRING)
                .rule("\\\\.", STRING)
                .pop("\"\"\"", STRING)
                .rule("[^\"\\\\]+", STRING)
                .state("triple-single", STRING)
                .rule("\\\\.", STRING)
                .pop("'''", STRING)
                .rule("[^'\\\\]+", STRING)
                .build();
    }

    static Tokenizer json() {
        return RuleLexer.builder("json")
                .rule("\\s+", null)
                .rule("\"(?:[^\"\\\\\\n]|\\\\.)*\"(?=\\s*:)", KEY)
                .rule("\"(?:[^\"\\\\\\n]|\\\\.)*\"", STRING)
                .rule("\\b(?:true|false|null)\\b", CONSTANT)
                .rule("-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?", NUMBER)
                .rule("//[^\\n]*", COMMENT)
                .build();
    }

    static Tokenizer properties() {
        return RuleLexer.builder("properties")
                .rule("^[ \\t]*[#!;][^\\n]*", COMMENT)
                .rule("^[ \\t]*\\[[^\\]\\n]*\\][ \\t]*$", HEADING)
                .groups("^([ \\t]*)((?:[^=:\\s\\\\#!;\\[]|\\\\.)(?:[^=:\\s\\\\]|\\\\.)*)(?=[ \\t]*[=:]|[ \\t]+\\S)",
                        null, null, KEY)
                .rule("\\$\\{[^}\\n]*\\}", VARIABLE)
                .rule("[^$\\n]+", null)
                .build();
    }

    static Tokenizer protobuf() {
        Words words = Words.matchingCase()
                .add(KEYWORD, "syntax edition package import option message enum service rpc returns repeated optional"
                        + " required oneof map reserved extend extensions stream to max weak public")
                .add(TYPE, "double float int32 int64 uint32 uint64 sint32 sint64 fixed32 fixed64 sfixed32 sfixed64"
                        + " bool string bytes")
                .add(CONSTANT, "true false")
                .otherwise(Words::capitalizedAsType)
                .build();
        return RuleLexer.builder("protobuf")
                .rule("[ \\t]+", null)
                .rule("//[^\\n]*", COMMENT)
                .push("/\\*", COMMENT, "comment")
                .rule(DQ_STRING, STRING)
                .rule(SQ_STRING, STRING)
                .words("[A-Za-z_]\\w*", words)
                .rule(C_NUMBER, NUMBER)
                .state("comment", COMMENT)
                .pop("\\*/", COMMENT)
                .rule("[^*]+", COMMENT)
                .build();
    }

    static Tokenizer diff() {
        return RuleLexer.builder("diff")
                .rule("^(?:diff|index|similarity|rename|new file|deleted file|old mode|new mode)\\b[^\\n]*", META)
                .rule("^(?:\\+\\+\\+|---)(?=[ \\t])[^\\n]*", META)
                .rule("^@@[^\\n]*", META)
                .rule("^\\+[^\\n]*", INSERTED)
                .rule("^-[^\\n]*", DELETED)
                .rule("[^\\n]+", null)
                .build();
    }

    /**
     * The description logic IKE documents write definitions in: a Manchester-like syntax of a frame keyword, a
     * name, and indented axioms whose properties end in a colon.
     */
    static Tokenizer descriptionLogic() {
        Words words = Words.matchingCase()
                .add(KEYWORD, "some only value min max exactly and or not that inverse Self")
                .build();
        String frames = "Concept|Class|ObjectProperty|DataProperty|AnnotationProperty|Individual|Datatype|SubClassOf"
                + "|EquivalentTo|DisjointWith|DisjointUnionOf|Domain|Range|Characteristics|SubPropertyOf"
                + "|SubPropertyChain|InverseOf|Annotations|Types|Facts|SameAs|DifferentFrom|Prefix|Ontology|Import|HasKey";
        return RuleLexer.builder("description-logic")
                .groups("^([ \\t]*)((?:" + frames + "):)", null, null, KEYWORD)
                .groups("^([ \\t]*)([A-Za-z][\\w-]*(?:[ \\t]+[A-Za-z][\\w-]*)*:)(?=[ \\t]|$)", null, null, KEY)
                .rule("[ \\t]+", null)
                .rule("(?://|#)[^\\n]*", COMMENT)
                .rule("\"[^\"\\n]*\"", STRING)
                .rule("'[^'\\n]*'", STRING)
                .rule("\\b(?:SCTID|LOINC|UUID|RxNorm|ICD-?10(?:-CM)?)(?=:)", KEY)
                .words("[A-Za-z_][\\w-]*", words)
                .rule("\\d+(?:\\.\\d+)?", NUMBER)
                .build();
    }

    /**
     * The block notation of IKE Documents' knowledge blocks, read by form (design topic
     * {@code dev-block-notation-colour} in ike-lab-documents). A word at the head of a line, followed by
     * {@code ::} for a field of a statement, {@code :} for a node of an outline or {@code =} for a value at a
     * node, is a key. A Koncept reference is the macro's name and the concept's symbol, its label plain. A
     * candidate is a keyword with its label emphasized, an identifier is an annotation, a statement reference is
     * a link, a measure's bounds are a number, a qualifier is a name and a value, and quoted text is a string.
     * The notation's joining words are keywords; any other word is plain.
     *
     * @param notation the notation whose joining words are keywords
     * @return the tokenizer
     */
    static Tokenizer blockNotation(BlockNotation notation) {
        Words.Builder words = Words.matchingCase();
        if (!notation.joiningWords().isEmpty()) {
            words.add(KEYWORD, String.join(" ", notation.joiningWords()));
        }
        String head = "^([ \\t]*)([A-Za-z_][\\w-]*)";
        String bracketed = "\\[((?:[^\\]\\\\\\n]|\\\\.)*)\\]";
        String bound = "[ \\t]*[^\\s,\\[\\]()]*[ \\t]*";
        return RuleLexer.builder(BlockNotation.LANGUAGE)
                .groups(head + "(::)(?=[ \\t]|$)", null, null, KEY, MARKUP)
                .groups(head + "(:)(?=[ \\t]|$)", null, null, KEY, MARKUP)
                .groups(head + "([ \\t]*=)(?=[ \\t]|$)", null, null, KEY, MARKUP)
                .rule("[ \\t]+", null)
                .rule(DQ_STRING, STRING)
                .groups("(k:)([^\\s\\[\\]]*)" + bracketed, null, BUILTIN, TYPE, null)
                .groups("(candidate|clarify)" + bracketed, null, KEYWORD, EMPHASIS)
                .rule("@id=(?:<[^>\\n]*>|[^\\s\\[\\]]+)", ANNOTATION)
                .rule("anf:[\\w.-]+", LINK)
                .groups("([A-Za-z_][\\w-]*)=(?=k:|anf:|candidate\\[|clarify\\[|[\\[(\"])", null, ATTRIBUTE_NAME)
                .groups("([A-Za-z_][\\w-]*)=([^\\s\\[\\]\"]+)", null, ATTRIBUTE_NAME, ATTRIBUTE_VALUE)
                .rule("[\\[(]" + bound + "," + bound + "[\\])]", NUMBER)
                .words("[A-Za-z_][\\w-]*", words.build())
                .rule("-?\\d+(?:\\.\\d+)?", NUMBER)
                .build();
    }
}
