
package com.techqhat.compute;


import com.techqhat.data.lexing.*;
import com.techqhat.data.syntax.*;
//import com.techqhat.data.parsing.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * PARSER — Syntactic Structure Extractor
 * Compute Unit : Pipeline Stage 2
 *
 * ── What this unit does ──────────────────────────────────────────────────────
 *
 * The Lexer revealed lexical structure: a typed sequence of vocabulary tokens.
 * This unit's sole responsibility is to extract the next structural depth:
 * the SYNTACTIC STRUCTURE — the abstract idea being expressed, represented
 * as an Abstract Syntax Tree (AST).
 *
 * Surface syntax is consumed and erased here. Keywords, punctuation, and
 * operators are positional signposts that locate abstract ideas in the token
 * stream. Once they have served that purpose, they vanish. The AST carries
 * only what the program *means structurally* — not how it was written.
 *
 * ── What this unit does NOT do ───────────────────────────────────────────────
 *
 * It does not resolve names. It does not verify types. It does not know
 * whether 'x' in 'let y = x + 1;' is bound anywhere. Those are latent
 * structures that the Semantic Analyzer will extract from this unit's output.
 *
 * ── Structure revealed at each internal stage ────────────────────────────────
 *
 *   TokenStream
 *     │ admitStream          → TokenStream  : vocabulary exists, parse can begin
 *     │ parseProgram         → ProgramNode  : full syntactic structure of program
 *     │   collectStatements  (recursive flatMap — threads cursor through railway)
 *     │     parseStatement   (dispatches on current token type)
 *     │       parseLetStatement             : 'let' ID '=' Expr ';'
 *     │         parseExpression             : Term ('+' Term)*
 *     │           parseTerm                 : INT_LITERAL | IDENTIFIER
 *     │           parseExpressionRest       : left-associative '+' accumulation
 *     ↓
 *   Result<ProgramNode, String>             : SYNTACTIC STRUCTURE or fault
 *
 * ── Compute unit discipline ───────────────────────────────────────────────────
 *
 * Every stage is a pure static function. The ParseCursor is an immutable
 * record — "advancing" produces a new cursor; no position counter is mutated.
 * The Result railway enforces short-circuit discipline: the first grammatical
 * fault collapses the entire parse via Err propagation. No stage below the
 * fault site is ever invoked.
 */
public class Parser {

    // =========================================================================
    // INTERNAL PARSE STATE  (DOP: state is data, not hidden in objects)
    // =========================================================================

    /**
     * PARSE CURSOR — Immutable Position Marker in the Token Stream
     *
     * A pure data record. Carries the full token list (shared reference,
     * never copied) and an integer position offset. Advancing produces a
     * new ParseCursor at position + 1 — the original is structurally unchanged.
     *
     * Parse state is threaded explicitly through every stage function as a
     * function argument and return value. There is no shared mutable position.
     */
    private record ParseCursor(List<Token> tokens, int position) {

        boolean     hasMore()              { return position < tokens.size();  }
        boolean     isAtEnd()              { return position >= tokens.size(); }
        Token       current()              { return tokens.get(position);      }
        ParseCursor advance()              { return new ParseCursor(tokens, position + 1); }
        boolean     currentIs(String type) { return hasMore() && current().type().equals(type); }
    }

    /**
     * PARSE STEP — A Node Produced Alongside an Advanced Cursor
     *
     * Every parse function that extracts structure returns this type:
     * the AST node it built PLUS the cursor advanced past the tokens
     * it consumed. This is the mechanism by which parse state threads
     * through the flatMap chain without any shared mutable counter.
     *
     * N is unconstrained: it may be any ASTNode subtype, or String
     * for raw token values captured during consumption.
     */
    private record ParseStep<N>(N node, ParseCursor cursor) {}

    // =========================================================================
    // PUBLIC CONTRACT
    // =========================================================================

    /**
     * extractStructure — the pipeline-composable API.
     *
     * Accepts lexical structure (TokenStream), produces syntactic structure
     * (ProgramNode) wrapped in Result. This is what CompilerPipeline calls:
     *
     *   .flatMap(Parser::extractStructure)
     *
     * Returns Result on both tracks — the caller decides what to do with it.
     */
    public static Result<ProgramNode, String> extractStructure(TokenStream stream) {
        System.out.println("━━━ PARSER: SYNTACTIC ANALYSIS ━━━");

        return admitStream(stream)

            .peek   (s  -> trace("S1", "TokenStream",  s.tokens().size() + " tokens — parse admitted"))
            .peekErr(e  -> fault("S1", e))

            .map    (s  -> {
            return new ParseCursor(s.tokens(), 0);
        })
            .peek   (c  -> trace("S2", "ParseCursor",  "positioned at index 0"))

            .flatMap(Parser::parseProgram)
            .peek   (p  -> trace("S3", "ProgramNode",  p.statements().size()
                                  + " statements — syntactic structure complete"))
            .peekErr(e  -> fault("S3", e));
    }

    /**
     * parse — standalone entry point for direct use and testing.
     *
     * Drives the full pipeline and folds both tracks into a rendered report.
     * fold() is the only point where track identity is observed.
     */
    public static void parse(TokenStream stream) {
        String report = extractStructure(stream)
            .fold(
                Parser::renderSyntacticStructure,
                Parser::renderFault
            );
        System.out.println(report);
        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    }

    // =========================================================================
    // STRUCTURE EXTRACTION STAGES  (Pure — no mutation, no side effects)
    // =========================================================================

    /**
     * Stage 1 — Stream Admission
     *
     * Gate: the token stream must be non-null and non-empty before any
     * grammatical analysis begins. An empty stream contains no vocabulary —
     * there is no abstract idea to extract.
     */
    private static Result<TokenStream, String> admitStream(TokenStream stream) {
        return Result
            .ofNullable(stream, () -> "Token stream is null — no lexical structure to parse")
            .filter(
                s  -> !s.tokens().isEmpty(),
                ()  -> "Token stream is empty — no vocabulary to derive syntactic structure from"
            );
    }

    /**
     * Stage 2 — Program Parsing
     *
     * Iterates the full token stream, parsing one statement per iteration
     * until the stream is exhausted. The program is the aggregate of all
     * parsed statements.
     *
     * collectStatements threads the advancing cursor through a recursive
     * flatMap chain — no shared mutable state, no track inspection.
     * The first grammatical fault short-circuits the entire collection
     * via the Err railway.
     *
     * Structure revealed: the program is a valid sequence of statements.
     */
    private static Result<ProgramNode, String> parseProgram(ParseCursor cursor) {
        return collectStatements(cursor, Collections.emptyList())
            .map(ProgramNode::new);
    }

    /**
     * Recursively accumulates parsed statements until the cursor is exhausted.
     *
     * Each flatMap step: parse one statement → add to accumulator → recurse
     * with the advanced cursor. The first Err short-circuits the chain and
     * propagates to parseProgram without any explicit error handling here.
     *
     * Immutable accumulation: each step copies the list rather than mutating it.
     * The abstract structure is built up purely.
     */
    private static Result<List<StatementNode>, String> collectStatements(
            ParseCursor cursor, List<StatementNode> acc) {
        if (cursor.isAtEnd()) {
            return Result.ok(acc);
        }
        return parseStatement(cursor).flatMap(step -> {
            List<StatementNode> next = new ArrayList<>(acc);
            next.add(step.node());
            return collectStatements(step.cursor(), Collections.unmodifiableList(next));
        });
    }

    /**
     * Dispatches to the appropriate statement parser based on the current token.
     *
     * The current token's type and value determine the grammatical form.
     * Unknown forms are immediately faulted — no partial parse is attempted.
     */
    private static Result<ParseStep<StatementNode>, String> parseStatement(
            ParseCursor cursor) {
        if (cursor.isAtEnd()) {
            return Result.err("Unexpected end of token stream — statement expected");
        }
        Token current = cursor.current();
        return switch (current.type()) {
            case "KEYWORD" -> switch (current.value()) {
                case "let" -> parseLetStatement(cursor)
                                 .map(step -> new ParseStep<>(step.node(), step.cursor()));
                default    -> Result.err(
                    "Unknown keyword '" + current.value() + "' — no statement form recognises it"
                );
            };
            default -> Result.err(
                "Expected statement but found ["
                + current.type() + " : '" + current.value() + "']"
            );
        };
    }

    /**
     * Parses a let-statement:  'let' IDENTIFIER '=' Expression ';'
     *
     * The flatMap chain threads the cursor through each token consumption step.
     * Each step either advances the cursor (structural tokens — discarded)
     * or captures a value (name, expression) and advances (abstract tokens — retained).
     *
     * After this function returns, the surface tokens are gone.
     * Only the abstract structure survives:
     *   LetStatement( identifier: "x",  value: <ExpressionNode> )
     */
    private static Result<ParseStep<LetStatement>, String> parseLetStatement(
            ParseCursor cursor) {
        return expectKeyword(cursor, "let")                       // consume 'let'    — discarded
            .flatMap(c1 -> consumeToken(c1, "IDENTIFIER"))        // capture name     — retained
            .flatMap(nameStep ->
                expectType(nameStep.cursor(), "OPERATOR_ASSIGN")  // consume '='      — discarded
                .flatMap(c2 -> parseExpression(c2)                // parse value      — retained
                .flatMap(exprStep ->
                    expectType(exprStep.cursor(), "SEPARATOR")    // consume ';'      — discarded
                    .map(c3 -> new ParseStep<>(
                        new LetStatement(nameStep.node(), exprStep.node()),
                        c3
                    ))
                ))
            );
    }

    /**
     * Parses an expression:  Term ('+' Term)*
     *
     * Parses the first term, then delegates to parseExpressionRest to
     * accumulate any further '+'-separated terms left-associatively.
     *
     *   a + b + c  →  BinaryExpr(BinaryExpr(a, PLUS, b), PLUS, c)
     *
     * Grammar:
     *   Expression ::= Term ('+' Term)*
     */
    private static Result<ParseStep<ExpressionNode>, String> parseExpression(
            ParseCursor cursor) {
        return parseTerm(cursor).flatMap(firstStep ->
            parseExpressionRest(firstStep.cursor(), firstStep.node())
        );
    }

    /**
     * Accumulates left-associative binary expressions after the first term.
     *
     * If the current token is '+': consume it, parse the right term, wrap
     * the accumulated left and new right in BinaryExpr, then recurse.
     * Otherwise: the expression is complete — return accumulated left as-is.
     *
     * The recursion is the fold that builds the left-leaning tree structure.
     */
    private static Result<ParseStep<ExpressionNode>, String> parseExpressionRest(
            ParseCursor cursor, ExpressionNode left) {
        if (!cursor.currentIs("OPERATOR_PLUS")) {
            return Result.ok(new ParseStep<>(left, cursor));  // no '+' — expression complete
        }
        return expectType(cursor, "OPERATOR_PLUS")            // consume '+'       — discarded
            .flatMap(c -> parseTerm(c))                       // parse right term  — retained
            .flatMap(rightStep -> parseExpressionRest(
                rightStep.cursor(),
                new BinaryExpr(left, Operator.PLUS, rightStep.node())  // fold left
            ));
    }

    /**
     * Parses a term: an integer literal or an identifier reference.
     *
     * Uses Result.tryOf for integer conversion — a malformed literal is
     * caught on the railway and becomes Err rather than escaping as an
     * uncaught NumberFormatException.
     *
     * Grammar:
     *   Term ::= INT_LITERAL | IDENTIFIER
     */
    private static Result<ParseStep<ExpressionNode>, String> parseTerm(ParseCursor cursor) {
        if (cursor.isAtEnd()) {
            return Result.err("Expected term (literal or identifier) but reached end of stream");
        }
        return switch (cursor.current().type()) {
            case "INT_LITERAL" -> Result
                .tryOf(() -> Integer.valueOf(cursor.current().value()),
                    t  -> {
            return "Malformed integer literal '"
                    + cursor.current().value() + "': " + t.getMessage();
        }
                )
                .map(v -> new ParseStep<>(new IntLiteral(v), cursor.advance()));

            case "IDENTIFIER"  -> Result.ok(
                new ParseStep<>(new Identifier(cursor.current().value()), cursor.advance())
            );

            default -> Result.err(
                "Expected literal or identifier but found ["
                + cursor.current().type() + " : '" + cursor.current().value() + "']"
            );
        };
    }

    // =========================================================================
    // CURSOR PRIMITIVE OPERATIONS  (structural token consumption helpers)
    // =========================================================================

    /**
     * Expects the current token to be a keyword with the exact given value.
     * Validates both type and value. Advances and DISCARDS — keywords carry
     * no abstract value beyond their presence as structural signposts.
     */
    private static Result<ParseCursor, String> expectKeyword(
            ParseCursor cursor, String keyword) {
        if (cursor.isAtEnd())
            return Result.err("Expected keyword '" + keyword + "' but reached end of stream");
        Token t = cursor.current();
        if (!t.type().equals("KEYWORD") || !t.value().equals(keyword))
            return Result.err(
                "Expected keyword '" + keyword + "' but found ["
                + t.type() + " : '" + t.value() + "']"
            );
        return Result.ok(cursor.advance());
    }

    /**
     * Expects the current token to be of the given type.
     * Advances and DISCARDS — structural punctuation carries no abstract value.
     */
    private static Result<ParseCursor, String> expectType(
            ParseCursor cursor, String tokenType) {
        if (cursor.isAtEnd())
            return Result.err("Expected [" + tokenType + "] but reached end of stream");
        if (!cursor.current().type().equals(tokenType))
            return Result.err(
                "Expected [" + tokenType + "] but found ["
                + cursor.current().type() + " : '" + cursor.current().value() + "']"
            );
        return Result.ok(cursor.advance());
    }

    /**
     * Expects the current token to be of the given type AND captures its value.
     * Advances and RETAINS — value-bearing tokens (names, literals) carry
     * abstract structure that must survive into the AST.
     */
    private static Result<ParseStep<String>, String> consumeToken(
            ParseCursor cursor, String tokenType) {
        if (cursor.isAtEnd())
            return Result.err("Expected [" + tokenType + "] but reached end of stream");
        if (!cursor.current().type().equals(tokenType))
            return Result.err(
                "Expected [" + tokenType + "] but found ["
                + cursor.current().type() + " : '" + cursor.current().value() + "']"
            );
        return Result.ok(new ParseStep<>(cursor.current().value(), cursor.advance()));
    }

    // =========================================================================
    // TERMINAL RENDERERS  (fold targets — AST → human-readable structure report)
    // =========================================================================

    /**
     * Renders the extracted syntactic structure as an indented tree.
     *
     * Uses Java 21 sealed-type pattern matching — the compiler verifies
     * exhaustiveness over the sealed ASTNode hierarchy. Every possible node
     * form is covered; no default case is needed or reachable.
     *
     * This rendering makes the core insight visible: surface syntax is gone.
     * What remains is pure structural meaning.
     */
    private static String renderSyntacticStructure(ProgramNode program) {
        StringBuilder sb = new StringBuilder("\n[SYNTACTIC STRUCTURE EXTRACTED]\n");
        sb.append("Program\n");
        program.statements().forEach(stmt -> renderNode(stmt, 1, sb));
        return sb.toString();
    }

    private static void renderNode(ASTNode node, int depth, StringBuilder sb) {
        String pad = "  ".repeat(depth) + "↳ ";
        switch (node) {
            case ProgramNode p    -> {
                sb.append(pad).append("Program\n");
                p.statements().forEach(s -> renderNode(s, depth + 1, sb));
            }
            case LetStatement ls  -> {
                sb.append(pad).append("LetStatement\n");
                sb.append("  ".repeat(depth + 1)).append("  name  : '").append(ls.identifier()).append("'\n");
                sb.append("  ".repeat(depth + 1)).append("  value :\n");
                renderNode(ls.value(), depth + 2, sb);
            }
            case BinaryExpr be    -> {
                sb.append(pad).append("BinaryExpr [").append(be.operator()).append("]\n");
                renderNode(be.left(),  depth + 1, sb);
                renderNode(be.right(), depth + 1, sb);
            }
            case IntLiteral il    -> sb.append(pad).append("IntLiteral (").append(il.value()).append(")\n");
            case Identifier id    -> sb.append(pad).append("Identifier ('").append(id.name()).append("')\n");
        }
    }

    private static String renderFault(String error) {
        return "\n[SYNTACTIC STRUCTURE UNDEFINED]\n  ↳ " + error;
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