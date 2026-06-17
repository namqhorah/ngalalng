# Markdown Cheat Sheet (Example File)

This is a **generic Markdown template** showcasing essential formatting features.

---

## 1. Headers
# H1 (Largest)
## H2
### H3
#### H4
##### H5
###### H6 (Smallest)

---

## 2. Text Formatting
- **Bold** (`**text**` or `__text__`)
- *Italic* (`*text*` or `_text_`)
- ~~Strikethrough~~ (`~~text~~`)
- `Inline Code` (`` `code` ``)
- > Blockquote (prefix with `>`)

---

## 3. Lists
### Unordered List
- Item 1
- Item 2
  - Nested Item (indent with 2 spaces)

### Ordered List
1. First item
2. Second item
   1. Nested item (indent with 3 spaces)

### Task List
- [x] Completed task
- [ ] Pending task (`[ ]`)

---

## 4. Links
- [Hyperlink](https://example.com) (`[text](url)`)

---

## 5. Code Blocks
```java
package com.techqhat.compute;

import com.techqhat.data.lexing.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LEXER — Compute Unit : Stage 1 of the Compiler Pipeline
 *
 * Architectural contract:
 *   - Every transformation step is a pure static function
 *   - Data flows as Result<T, String> on a single railway
 *   - No step inspects the Result track directly — the Result type
 *     enforces short-circuit discipline through its own flatMap/map
 *   - Observability (logging) is injected via peek/peekErr — the
 *     pipeline shape stays pure, side-effects are structurally isolated
 *   - The terminal fold collapses both Ok and Err tracks into a
 *     rendered String; no orElse fallback object construction needed
 *
 * Data flow:
 *   String
 *     → readSource         → Result<SourceCode,  String>
 *     → validateCharacters → Result<CharArray,    String>
 *     → extractLexemes     → Result<RawLexemes,   String>
 *     → categorizeTokens   → Result<TokenStream,  String>
 *     → fold               → String  (terminal rendering)
 */
public class Lexer {

    // =========================================================================
    // PRE-COMPILED STATELESS REGEX PATTERNS (Thread-Safe, JVM-cached)
    // =========================================================================

    /** Step 2 — Rejects any character outside the language alphabet */
    private static final Pattern ILLEGAL_CHARACTER_MATCHER =
            Pattern.compile("[^a-zA-Z0-9_=\\+;\\s]");

    /** Step 3 — Extracts well-formed lexical fragments from the raw stream */
    private static final Pattern LEXEME_EXTRACTOR =
            Pattern.compile("let|[a-zA-Z_][a-zA-Z0-9_]*|\\d+|=|;|\\+");

    /** Step 4 — Domain validators: anchored so partial matches never pass */
    private static final Pattern IDENTIFIER_VALIDATOR =
            Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");
    private static final Pattern INT_LITERAL_VALIDATOR =
            Pattern.compile("^\\d+$");

    // =========================================================================
    // PUBLIC SERVICE ENTRY POINT
    // =========================================================================

    /**
     * Executes the full lexing pipeline and renders the result to stdout.
     *
     * fold() is the correct terminal here — it forces exhaustive handling
     * of both Ok(TokenStream) and Err(String) without constructing a
     * synthetic fallback object. The two lambdas are the only place in the
     * entire class where track identity matters.
     * @param scriptInput
     */
    public static void lex(String scriptInput) {
        System.out.println("━━━ LEXER INPUT STREAM ━━━");
        System.out.println("  \"" + scriptInput + "\"");

        String pipelineReport = readSource(scriptInput)

            // ── Stage boundary: observe what readSource produced ────────────
            .peek   (src -> System.out.println("[S1:OK ] SourceCode accepted  → length=" + src.text().length()))
            .peekErr(e   -> System.out.println("[S1:ERR] readSource fault     → " + e))

            // ── Stage 2 ──────────────────────────────────────────────────────
            .flatMap(Lexer::validateCharacters)
            .peek   (ca  -> System.out.println("[S2:OK ] CharArray produced   → " + ca.characters().length + " chars"))
            .peekErr(e   -> System.out.println("[S2:ERR] Character validation → " + e))

            // ── Stage 3 ──────────────────────────────────────────────────────
            .flatMap(Lexer::extractLexemes)
            .peek   (rl  -> System.out.println("[S3:OK ] RawLexemes extracted → " + rl.substrings().size() + " fragments"))
            .peekErr(e   -> System.out.println("[S3:ERR] Lexeme extraction    → " + e))

            // ── Stage 4 ──────────────────────────────────────────────────────
            .flatMap(Lexer::categorizeTokens)
            .peek   (ts  -> System.out.println("[S4:OK ] TokenStream built    → " + ts.tokens().size() + " tokens"))
            .peekErr(e   -> System.out.println("[S4:ERR] Token categorization → " + e))

            // ── Terminal: collapse both tracks into a rendered report ────────
            .fold(
                Lexer::renderTokenStream,   // Ok  track → structured token layout
                Lexer::renderPipelineFault  // Err track → fault report
            );

        System.out.println(pipelineReport);
        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    }

    // =========================================================================
    // TERMINAL RENDERERS  (fold targets — pure String producers)
    // =========================================================================

    /** Renders the Ok track: formats every token in the stream */
    private static String renderTokenStream(TokenStream stream) {
        StringBuilder sb = new StringBuilder("\n[PIPELINE OK] Token Layout:\n");
        for (Token t : stream.tokens()) {
            sb.append("  ↳ [")
              .append(t.type())
              .append(" : '")
              .append(t.value())
              .append("']\n");
        }
        return sb.toString();
    }

    /** Renders the Err track: formats the fault for the caller */
    private static String renderPipelineFault(String error) {
        return "\n[PIPELINE FAULT]\n  ↳ " + error;
    }

    // =========================================================================
    // PRIVATE STATIC TRANSFORMATION STEPS (Pure Data Processors)
    // =========================================================================

    /**
     * Stage 1 — readSource
     *
     * Lifts a raw String into the SourceCode domain type.
     * filter() enforces the non-blank invariant directly on the value
     * rather than a manual if-guard — the predicate is the specification.
     */
    private static Result<SourceCode, String> readSource(String raw) {
        return Result
            .ofNullable(raw, () -> "[S1] Source input is null")
            .map(SourceCode::new)
            .filter(
                src -> !src.text().isBlank(),
                ()  -> "[S1] Source input is blank — nothing to process"
            );
    }

    /**
     * Stage 2 — validateCharacters
     *
     * Scans the raw text for any character outside the language alphabet.
     * mapErr enriches the error with the stage prefix so a fault that
     * short-circuits here carries its origin when it reaches fold().
     */
    private static Result<CharArray, String> validateCharacters(SourceCode source) {
        Matcher illegalMatcher = ILLEGAL_CHARACTER_MATCHER.matcher(source.text());

        if (illegalMatcher.find()) {
            return Result.<CharArray, String>err(
                "Contaminated source stream. Illegal element: '"
                + illegalMatcher.group()
                + "' at position " + illegalMatcher.start()
            ).mapErr(e -> "[S2] " + e);
        }

        return Result.ok(new CharArray(source.text().toCharArray()));
    }

    /**
     * Stage 3 — extractLexemes
     *
     * Pulls all recognisable language fragments out of the character stream.
     * filter() enforces the post-condition: a valid source with valid characters
     * must yield at least one fragment — an empty result is a pipeline fault.
     *
     * tryOf wraps the String construction defensively; a null CharArray would
     * surface as a controlled Err rather than a raw NullPointerException.
     */
    private static Result<RawLexemes, String> extractLexemes(CharArray array) {
        return Result
            .tryOf(
                () -> new String(array.characters()),
                t  -> "[S3] CharArray materialisation failed: " + t.getMessage()
            )
            .map(data -> {
                List<String> fragments = new ArrayList<>();
                Matcher matcher = LEXEME_EXTRACTOR.matcher(data);
                while (matcher.find()) fragments.add(matcher.group());
                return new RawLexemes(fragments);
            })
            .filter(
                rl -> !rl.substrings().isEmpty(),
                ()  -> "[S3] No recognisable lexemes found — source may be whitespace-only"
            );
    }

    /**
     * Stage 4 — categorizeTokens
     *
     * Assigns a domain type to every raw fragment via exhaustive switch.
     * A fragment that passes the alphabet check (Stage 2) but matches no
     * known pattern is a geometry violation — returned as Err immediately,
     * short-circuiting any remaining fragments.
     *
     * filter() guards the post-condition: a non-empty RawLexemes must
     * produce a non-empty TokenStream.
     */
    private static Result<TokenStream, String> categorizeTokens(RawLexemes lexemes) {
        List<Token> processedTokens = new ArrayList<>();

        for (String fragment : lexemes.substrings()) {
            Token token = switch (fragment) {
                case "let" -> new Token("KEYWORD",         "let");
                case "="   -> new Token("OPERATOR_ASSIGN", "=");
                case ";"   -> new Token("SEPARATOR",       ";");
                case "+"   -> new Token("OPERATOR_PLUS",   "+");
                default    -> {
                    if (INT_LITERAL_VALIDATOR.matcher(fragment).matches())
                        yield new Token("INT_LITERAL", fragment);
                    if (IDENTIFIER_VALIDATOR.matcher(fragment).matches())
                        yield new Token("IDENTIFIER",  fragment);
                    yield null;
                }
            };

            if (token == null) {
                return Result.<TokenStream, String>err(
                    "Lexeme geometry violation for fragment: '" + fragment + "'"
                ).mapErr(e -> "[S4] " + e);
            }

            processedTokens.add(token);
        }

        return Result
            .<TokenStream, String>ok(new TokenStream(processedTokens))
            .filter(
                ts -> !ts.tokens().isEmpty(),
                ()  -> "[S4] TokenStream is empty after categorization"
            );
    }
}