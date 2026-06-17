package com.techqhat.compute;

import com.techqhat.data.lexing.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LEXER — Lexical Structure Extractor
 * Compute Unit : Pipeline Stage 1
 *
 * ── What this unit does ──────────────────────────────────────────────────────
 *
 * Source code arrives as data with latent structure at multiple depths.
 * This unit's sole responsibility is to extract ONE of those depths:
 * the LEXICAL STRUCTURE — the typed token vocabulary of the program.
 *
 * The lexical structure was always present in the raw text.
 * This unit makes it explicit, validated, and addressable.
 *
 * ── What this unit does NOT do ───────────────────────────────────────────────
 *
 * It does not know grammar. It does not know what a valid statement looks like.
 * It does not know types, scopes, or meaning. Those are latent structures
 * that deeper compute units will extract from this unit's output.
 *
 * ── Structure revealed at each internal stage ────────────────────────────────
 *
 *   String
 *     │ readSource          → SourceCode    : source exists and is non-empty
 *     │ validateCharacters  → CharArray     : alphabet is known and bounded
 *     │ extractLexemes      → RawLexemes    : token boundaries are located
 *     │ categorizeTokens    → TokenStream   : token types are assigned
 *     ↓
 *   Result<TokenStream, String>             : LEXICAL STRUCTURE or fault
 *
 * ── Compute unit discipline ───────────────────────────────────────────────────
 *
 * Every stage is a pure static function. No stage mutates state. No stage
 * inspects the Result track — the Result type enforces short-circuit discipline
 * structurally. The Err track carries the fault to fold(); no stage below
 * the fault site is ever invoked.
 */
public class Lexer {

    // =========================================================================
    // PRE-COMPILED ALPHABET AND BOUNDARY PATTERNS
    // These encode the lexical specification of the language as data.
    // =========================================================================

    /** Defines the legal alphabet — any character outside this is a fault */
    private static final Pattern ILLEGAL_CHARACTER =
            Pattern.compile("[^a-zA-Z0-9_=\\+;\\s]");

    /** Defines token boundary rules — locates every valid lexeme in sequence */
    private static final Pattern LEXEME_BOUNDARY =
            Pattern.compile("let|[a-zA-Z_][a-zA-Z0-9_]*|\\d+|=|;|\\+");

    /** Domain validators — anchored so partial matches are structurally rejected */
    private static final Pattern VALID_IDENTIFIER =
            Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");
    private static final Pattern VALID_INT_LITERAL =
            Pattern.compile("^\\d+$");

    // =========================================================================
    // PUBLIC CONTRACT
    // =========================================================================

    /**
     * Entry point: accepts raw source text, executes the structure-extraction
     * pipeline, and renders the resulting lexical structure or fault report.
     *
     * fold() is the only point where track identity is observed.
     * Both outcomes — lexical structure or fault — are first-class results.
     * @param scriptInput
     */
    public static void lex(String scriptInput) {
        System.out.println("━━━ LEXER: SOURCE INPUT ━━━");
        System.out.println("  \"" + scriptInput + "\"");
                 ////Data INPUT CHANNEL
        String report = readSource(scriptInput)
            .peek   (s  -> trace("S1", "SourceCode",  "length=" + s.text().length()))
            .peekErr(e  -> fault("S1", e))

            .flatMap(Lexer::validateCharacters)
            .peek   (ca -> trace("S2", "CharArray",   ca.characters().length + " chars — alphabet verified"))
            .peekErr(e  -> fault("S2", e))

            .flatMap(Lexer::extractLexemes)
            .peek   (rl -> trace("S3", "RawLexemes",  rl.substrings().size() + " boundaries located"))
            .peekErr(e  -> fault("S3", e))

            .flatMap(Lexer::categorizeTokens)
            .peek   (ts -> trace("S4", "TokenStream", ts.tokens().size() + " typed tokens — lexical structure complete"))
            .peekErr(e  -> fault("S4", e))

            .fold(
                Lexer::renderLexicalStructure,  // Ok  — structure was extracted
                Lexer::renderFault              // Err — structure could not be extracted
            );

        System.out.println(report);
        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    }

    // =========================================================================
    // STRUCTURE EXTRACTION STAGES  (Pure — no mutation, no side effects)
    // =========================================================================

    /**
     * Stage 1 — Source Admission
     *
     * Enforces that data exists before any structural analysis begins.
     * A null or blank input carries no structure — it is not a fault of
     * analysis, it is an absence of data. Admitted as SourceCode on pass.
     */
    private static Result<SourceCode, String> readSource(String raw) {
        return Result
            .ofNullable(raw, () -> "Source input is null — no data to analyse")
            .map(SourceCode::new)
            .filter(
                src -> !src.text().isBlank(),
                ()  -> "Source input is blank — no structure present"
            );
    }

    /**
     * Stage 2 — Alphabet Validation
     *
     * Determines whether the character sequence belongs entirely to the
     * language's defined alphabet. A character outside the alphabet cannot
     * be part of any token — its presence makes lexical structure undefined.
     *
     * Structure revealed: the character set is bounded and known.
     */
    private static Result<CharArray, String> validateCharacters(SourceCode source) {
        Matcher illegal = ILLEGAL_CHARACTER.matcher(source.text());
        if (illegal.find()) {
            return Result.<CharArray, String>err(
                "Character '" + illegal.group() + "' at position " + illegal.start()
                + " is outside the language alphabet — lexical structure undefined"
            );
        }
        return Result.ok(new CharArray(source.text().toCharArray()));
    }

    /**
     * Stage 3 — Boundary Location
     *
     * Segments the validated character stream into discrete lexeme fragments
     * by applying the language's token boundary rules. Whitespace dissolves;
     * only structurally meaningful substrings survive.
     *
     * Structure revealed: token boundaries are located within the stream.
     */
    private static Result<RawLexemes, String> extractLexemes(CharArray array) {
        return Result
            .tryOf(
                () -> new String(array.characters()),
                t  -> "Character array materialisation failed: " + t.getMessage()
            )
            .map(data -> {
                List<String> fragments = new ArrayList<>();
                Matcher m = LEXEME_BOUNDARY.matcher(data);
                while (m.find()) fragments.add(m.group());
                return new RawLexemes(fragments);
            })
            .filter(
                rl -> !rl.substrings().isEmpty(),
                ()  -> "No lexeme boundaries found — source contains no recognisable vocabulary"
            );
    }

    /**
     * Stage 4 — Type Assignment
     *
     * Binds every raw fragment to its domain type within the language's
     * vocabulary. This is the final act of lexical structure extraction:
     * each fragment becomes a Token — a typed, named unit of vocabulary.
     *
     * A fragment that passed alphabet validation but matches no known
     * type is a geometry violation: the character sequence exists but
     * does not correspond to any valid token shape in the language.
     *
     * Structure revealed: the complete typed token vocabulary of the program.
     */
    private static Result<TokenStream, String> categorizeTokens(RawLexemes lexemes) {
        List<Token> tokens = new ArrayList<>();

        for (String fragment : lexemes.substrings()) {
            Token token = switch (fragment) {
                case "let" -> new Token("KEYWORD",         "let");
                case "="   -> new Token("OPERATOR_ASSIGN", "=");
                case ";"   -> new Token("SEPARATOR",       ";");
                case "+"   -> new Token("OPERATOR_PLUS",   "+");
                default    -> {
                    if (VALID_INT_LITERAL.matcher(fragment).matches())
                        yield new Token("INT_LITERAL", fragment);
                    if (VALID_IDENTIFIER.matcher(fragment).matches())
                        yield new Token("IDENTIFIER",  fragment);
                    yield null;
                }
            };

            if (token == null) {
                return Result.<TokenStream, String>err(
                    "Fragment '" + fragment + "' passes alphabet check but"
                    + " matches no token type — lexeme geometry violation"
                );
            }
            tokens.add(token);
        }

        return Result
            .<TokenStream, String>ok(new TokenStream(tokens))
            .filter(
                ts -> !ts.tokens().isEmpty(),
                ()  -> "TokenStream is empty after type assignment — no lexical structure produced"
            );
    }

    // =========================================================================
    // TERMINAL RENDERERS  (fold targets — structure → human-readable report)
    // =========================================================================

    private static String renderLexicalStructure(TokenStream stream) {
        StringBuilder sb = new StringBuilder("\n[LEXICAL STRUCTURE EXTRACTED]\n");
        stream.tokens().forEach(t ->
            sb.append(" ➤ [")
              .append(String.format("%-16s", t.type()))
              .append(" | '").append(t.value()).append("']\n")
        );
        return sb.toString();
    }

    private static String renderFault(String error) {
        return "\n[LEXICAL STRUCTURE UNDEFINED]\n  ↳ " + error;
    }

    // =========================================================================
    // PIPELINE OBSERVABILITY  (pure side-effect hooks — do not alter data)
    // =========================================================================

    private static void trace(String stage, String type, String detail) {
        System.out.printf("  [%s:OK ] %-12s → %s%n", stage, type, detail);
    }

    private static void fault(String stage, String error) {
        System.out.printf("  [%s:ERR] %s%n", stage, error);
    }
}