
package Versions;

import java.util.*;
import java.util.stream.*;

// =============================================================================
// PURE DATA: TOKENS AND AST NODES (No Methods, No Behavior)
// =============================================================================

/**
 * Token: Pure data. No methods, no behavior.
 * Just a container for type and value.
 */
public record Token(String type, String value) {}


// =============================================================================
// AST NODES: Pure Data Structures (No Methods, No Visitors)
// =============================================================================

/**
 * AstNode: Sealed interface for pure data.
 * No methods, no behavior. Just a marker for the hierarchy.
 */
public sealed interface AstNode permits
    Declaration, Assignment, Literal, Identifier, BinaryOp,
    If, While, Block, ExpressionStatement
{}

// --- Leaf Nodes ---
public record Literal(String value) implements AstNode {}
public record Identifier(String name) implements AstNode {}

// --- Composite Nodes ---
public record Declaration(Identifier identifier, AstNode expression) implements AstNode {}
public record Assignment(Identifier identifier, AstNode expression) implements AstNode {}
public record BinaryOp(AstNode left, String operator, AstNode right) implements AstNode {}
public record If(AstNode condition, AstNode thenBranch, AstNode elseBranch) implements AstNode {}
public record While(AstNode condition, AstNode body) implements AstNode {}
public record Block(List<AstNode> statements) implements AstNode {}
public record ExpressionStatement(AstNode expression) implements AstNode {}


// =============================================================================
// PARSER: Pure Function (TokenStream → AstNode)
// =============================================================================

/**
 * Parser: A pure function that transforms TokenStream → List<AstNode>.
 * No state mutation. All helper methods are private and pure.
 */
public final class Parser {
    private final List<Token> tokens;
    private int current = 0; // Encapsulated state (only modified in advance())

    public Parser(TokenStream tokenStream) {
        this.tokens = tokenStream.tokens();
    }

    // --- Public API: Pure function ---
    public List<AstNode> parseProgram() {
        List<AstNode> statements = new ArrayList<>();
        while (!isAtEnd()) {
            statements.add(parseStatement());
        }
        return List.copyOf(statements); // Immutable
    }

    // --- Statement Parsing ---
    private AstNode parseStatement() {
        Token token = peek();
        return switch (token.type() + "|" + token.value()) {
            case "KEYWORD|let"   -> parseDeclaration();
            case "KEYWORD|if"    -> parseIf();
            case "KEYWORD|while" -> parseWhile();
            case "BRACE_OPEN|{"  -> parseBlock();
            default              -> parseExpressionStatement();
        };
    }

    private Declaration parseDeclaration() {
        consume("KEYWORD", "let");
        Token identifier = consume("IDENTIFIER");
        consume("OPERATOR_ASSIGN", "=");
        AstNode expression = parseExpression();
        consume("SEPARATOR", ";");
        return new Declaration(new Identifier(identifier.value()), expression);
    }

    private If parseIf() {
        consume("KEYWORD", "if");
        consume("PAREN_OPEN", "(");
        AstNode condition = parseExpression();
        consume("PAREN_CLOSE", ")");
        AstNode thenBranch = parseStatement();
        AstNode elseBranch = match("KEYWORD", "else") ? (advance(), parseStatement()) : null;
        return new If(condition, thenBranch, elseBranch);
    }

    private While parseWhile() {
        consume("KEYWORD", "while");
        consume("PAREN_OPEN", "(");
        AstNode condition = parseExpression();
        consume("PAREN_CLOSE", ")");
        AstNode body = parseStatement();
        return new While(condition, body);
    }

    private Block parseBlock() {
        consume("BRACE_OPEN", "{");
        List<AstNode> statements = new ArrayList<>();
        while (!match("BRACE_CLOSE") && !isAtEnd()) {
            statements.add(parseStatement());
        }
        consume("BRACE_CLOSE", "}");
        return new Block(List.copyOf(statements));
    }

    private ExpressionStatement parseExpressionStatement() {
        AstNode expression = parseExpression();
        if (match("SEPARATOR", ";")) advance();
        return new ExpressionStatement(expression);
    }

    // --- Expression Parsing ---
    private AstNode parseExpression() { return parseComparison(); }

    private AstNode parseComparison() {
        AstNode left = parseAddition();
        while (matchAny("OPERATOR_EQUAL", "OPERATOR_NOT_EQUAL", "OPERATOR_LESS", "OPERATOR_GREATER")) {
            Token op = advance();
            AstNode right = parseAddition();
            left = new BinaryOp(left, op.value(), right);
        }
        return left;
    }

    private AstNode parseAddition() {
        AstNode left = parseMultiplication();
        while (matchAny("OPERATOR_PLUS", "OPERATOR_MINUS")) {
            Token op = advance();
            AstNode right = parseMultiplication();
            left = new BinaryOp(left, op.value(), right);
        }
        return left;
    }

    private AstNode parseMultiplication() {
        AstNode left = parsePrimary();
        while (matchAny("OPERATOR_MULTIPLY", "OPERATOR_DIVIDE")) {
            Token op = advance();
            AstNode right = parsePrimary();
            left = new BinaryOp(left, op.value(), right);
        }
        return left;
    }

    private AstNode parsePrimary() {
        Token token = peek();
        return switch (token.type()) {
            case "INT_LITERAL" -> new Literal(consume("INT_LITERAL").value());
            case "IDENTIFIER"  -> new Identifier(consume("IDENTIFIER").value());
            case "PAREN_OPEN"  -> (consume("PAREN_OPEN"), parseExpression(), consume("PAREN_CLOSE"), parseExpression());
            default -> throw new ParseError(token, "Expected literal, identifier, or '('");
        };
    }

    // --- State Management (Encapsulated) ---
    private boolean match(String type, String value) {
        if (isAtEnd()) return false;
        Token t = peek();
        return t.type().equals(type) && t.value().equals(value);
    }

    private boolean match(String type) {
        return !isAtEnd() && peek().type().equals(type);
    }

    private boolean matchAny(String... types) {
        return !isAtEnd() && Arrays.asList(types).contains(peek().type());
    }

    private Token consume(String type, String value) {
        if (match(type, value)) return advance();
        throw new ParseError(peek(), "Expected " + type + "='" + value + "'");
    }

    private Token consume(String type) {
        if (match(type)) return advance();
        throw new ParseError(peek(), "Expected " + type);
    }

    private Token advance() {
        if (!isAtEnd()) current++;
        return previous();
    }

    private Token peek() {
        return isAtEnd() ? new Token("EOF", "") : tokens.get(current);
    }

    private Token previous() {
        return tokens.get(current - 1);
    }

    private boolean isAtEnd() {
        return current >= tokens.size();
    }

    public static class ParseError extends RuntimeException {
        public final Token token;
        public ParseError(Token token, String message) {
            super(message + " at " + token);
            this.token = token;
        }
    }
}


// =============================================================================
// SYMBOLIC MANIPULATION: Pure Functions (AstNode → AstNode)
// =============================================================================

/**
 * AstTransform: Pure functions for symbolic manipulation of ASTs.
 * No mutation. No visitors. Just data → data.
 */
public final class AstTransform {
    // --- Example: Constant Folding ---
    // Replaces expressions like `5 + 3` with `8` at compile time.
    public static AstNode foldConstants(AstNode node) {
        return switch (node) {
            case BinaryOp b -> {
                AstNode left = foldConstants(b.left());
                AstNode right = foldConstants(b.right());
                
                // If both sides are literals, compute the result
                if (left instanceof Literal l && right instanceof Literal r) {
                    try {
                        int leftVal = Integer.parseInt(l.value());
                        int rightVal = Integer.parseInt(r.value());
                        int result = switch (b.operator()) {
                            case "+" -> leftVal + rightVal;
                            case "-" -> leftVal - rightVal;
                            case "*" -> leftVal * rightVal;
                            case "/" -> leftVal / rightVal;
                            default -> throw new IllegalArgumentException("Unknown operator: " + b.operator());
                        };
                        yield new Literal(String.valueOf(result));
                    } catch (NumberFormatException e) {
                        yield new BinaryOp(left, b.operator(), right); // Fallback
                    }
                }
                yield new BinaryOp(left, b.operator(), right);
            }
            case Declaration d -> new Declaration(d.identifier(), foldConstants(d.expression()));
            case Assignment a -> new Assignment(a.identifier(), foldConstants(a.expression()));
            case If i -> new If(
                foldConstants(i.condition()),
                foldConstants(i.thenBranch()),
                i.elseBranch() != null ? foldConstants(i.elseBranch()) : null
            );
            case While w -> new While(
                foldConstants(w.condition()),
                foldConstants(w.body())
            );
            case Block b -> new Block(
                b.statements().stream()
                    .map(AstTransform::foldConstants)
                    .toList()
            );
            case ExpressionStatement e -> new ExpressionStatement(foldConstants(e.expression()));
            default -> node; // Literal, Identifier: no change
        };
    }

    // --- Example: Substitution (Replace all occurrences of a variable) ---
    public static AstNode substitute(AstNode node, String variable, AstNode replacement) {
        return switch (node) {
            case Identifier i -> i.name().equals(variable) ? replacement : node;
            case BinaryOp b -> new BinaryOp(
                substitute(b.left(), variable, replacement),
                b.operator(),
                substitute(b.right(), variable, replacement)
            );
            case Declaration d -> new Declaration(
                d.identifier(),
                substitute(d.expression(), variable, replacement)
            );
            case Assignment a -> new Assignment(
                a.identifier(),
                substitute(a.expression(), variable, replacement)
            );
            case If i -> new If(
                substitute(i.condition(), variable, replacement),
                substitute(i.thenBranch(), variable, replacement),
                i.elseBranch() != null ? substitute(i.elseBranch(), variable, replacement) : null
            );
            case While w -> new While(
                substitute(w.condition(), variable, replacement),
                substitute(w.body(), variable, replacement)
            );
            case Block b -> new Block(
                b.statements().stream()
                    .map(n -> substitute(n, variable, replacement))
                    .toList()
            );
            case ExpressionStatement e -> new ExpressionStatement(
                substitute(e.expression(), variable, replacement)
            );
            default -> node; // Literal: no change
        };
    }

    // --- Example: Inline Variables (Replace `let x = 5; y = x + 1;` with `y = 5 + 1;`) ---
    public static List<AstNode> inlineVariables(List<AstNode> program) {
        // Collect all declarations
        Map<String, AstNode> declarations = new HashMap<>();
        List<AstNode> inlined = new ArrayList<>();
        
        for (AstNode node : program) {
            if (node instanceof Declaration d) {
                declarations.put(d.identifier().name(), d.expression());
            } else {
                inlined.add(node);
            }
        }
        
        // Substitute all uses of declared variables
        return inlined.stream()
            .map(n -> substituteAll(n, declarations))
            .toList();
    }

    private static AstNode substituteAll(AstNode node, Map<String, AstNode> declarations) {
        AstNode result = node;
        for (var entry : declarations.entrySet()) {
            result = substitute(result, entry.getKey(), entry.getValue());
        }
        return result;
    }
}


// =============================================================================
// DATA FLOW: Pure Functions for Processing ASTs
// =============================================================================

/**
 * AstQuery: Pure functions to query ASTs (e.g., find all identifiers, count nodes).
 */
public final class AstQuery {
    // --- Count all nodes in the AST ---
    public static long countNodes(AstNode node) {
        return switch (node) {
            case Literal __ -> 1;
            case Identifier __ -> 1;
            case Declaration d -> 1 + countNodes(d.identifier()) + countNodes(d.expression());
            case Assignment a -> 1 + countNodes(a.identifier()) + countNodes(a.expression());
            case BinaryOp b -> 1 + countNodes(b.left()) + countNodes(b.right());
            case If i -> 1 + countNodes(i.condition()) + countNodes(i.thenBranch()) +
                          (i.elseBranch() != null ? countNodes(i.elseBranch()) : 0);
            case While w -> 1 + countNodes(w.condition()) + countNodes(w.body());
            case Block b -> 1 + b.statements().stream().mapToLong(AstQuery::countNodes).sum();
            case ExpressionStatement e -> 1 + countNodes(e.expression());
        };
    }

    // --- Find all identifiers in the AST ---
    public static List<String> findIdentifiers(AstNode node) {
        return switch (node) {
            case Identifier i -> List.of(i.name());
            case Declaration d -> Stream.concat(
                Stream.of(d.identifier().name()),
                findIdentifiers(d.expression()).stream()
            ).toList();
            case Assignment a -> Stream.concat(
                Stream.of(a.identifier().name()),
                findIdentifiers(a.expression()).stream()
            ).toList();
            case BinaryOp b -> Stream.concat(
                findIdentifiers(b.left()).stream(),
                findIdentifiers(b.right()).stream()
            ).toList();
            case If i -> Stream.of(
                findIdentifiers(i.condition()),
                findIdentifiers(i.thenBranch()),
                i.elseBranch() != null ? findIdentifiers(i.elseBranch()) : List.of()
            ).flatMap(List::stream).toList();
            case While w -> Stream.concat(
                findIdentifiers(w.condition()).stream(),
                findIdentifiers(w.body()).stream()
            ).toList();
            case Block b -> b.statements().stream()
                .flatMap(n -> findIdentifiers(n).stream())
                .toList();
            case ExpressionStatement e -> findIdentifiers(e.expression());
            default -> List.of(); // Literal: no identifiers
        };
    }

    // --- Check if AST contains a specific identifier ---
    public static boolean containsIdentifier(AstNode node, String name) {
        return switch (node) {
            case Identifier i -> i.name().equals(name);
            case Declaration d -> d.identifier().name().equals(name) || 
                                  containsIdentifier(d.expression(), name);
            case Assignment a -> a.identifier().name().equals(name) || 
                                 containsIdentifier(a.expression(), name);
            case BinaryOp b -> containsIdentifier(b.left(), name) || 
                               containsIdentifier(b.right(), name);
            case If i -> containsIdentifier(i.condition(), name) || 
                         containsIdentifier(i.thenBranch(), name) ||
                         (i.elseBranch() != null && containsIdentifier(i.elseBranch(), name));
            case While w -> containsIdentifier(w.condition(), name) || 
                            containsIdentifier(w.body(), name);
            case Block b -> b.statements().stream()
                .anyMatch(n -> containsIdentifier(n, name));
            case ExpressionStatement e -> containsIdentifier(e.expression(), name);
            default -> false; // Literal: no identifiers
        };
    }
}


// =============================================================================
// RENDERING: Pure Function (AstNode → String)
// =============================================================================

/**
 * AstRenderer: Pure function to convert AST to a readable string.
 * No visitors. Just pattern matching.
 */
public final class AstRenderer {
    public static String render(AstNode node) {
        return switch (node) {
            case Literal l -> "Literal(" + l.value() + ")";
            case Identifier i -> "Identifier(" + i.name() + ")";
            case Declaration d -> "Declaration(" + render(d.identifier()) + ", " + render(d.expression()) + ")";
            case Assignment a -> "Assignment(" + render(a.identifier()) + ", " + render(a.expression()) + ")";
            case BinaryOp b -> "BinaryOp(" + render(b.left()) + ", " + b.operator() + ", " + render(b.right()) + ")";
            case If i -> "If(condition=" + render(i.condition()) + 
                          ", then=" + render(i.thenBranch()) +
                          (i.elseBranch() != null ? ", else=" + render(i.elseBranch()) : ")");
            case While w -> "While(condition=" + render(w.condition()) + ", body=" + render(w.body()) + ")";
            case Block b -> "Block[" + b.statements().stream()
                .map(AstRenderer::render)
                .collect(Collectors.joining(", ")) + "]";
            case ExpressionStatement e -> "ExpressionStatement(" + render(e.expression()) + ")";
        };
    }
}


// =============================================================================
// PIPELINE: Data Flow from Source → Tokens → AST → Transformed AST
// =============================================================================

public final class DataFlowPipeline {
    public static void main(String[] args) {
        // --- Input Program ---
        String input = """
            let x = 5;
            let y = 10;
            let z = x + y * 2;
            if (z > x) {
                let w = z - 5;
            }
        """;

        // --- Step 1: Lexing (TokenStream) ---
        Result<TokenStream, String> lexResult = Lexer.lexToTokenStream(input.trim());
        if (lexResult.isErr()) {
            System.err.println("Lexer error: " + lexResult.unwrapErr());
            return;
        }
        TokenStream tokenStream = lexResult.unwrap();

        // --- Step 2: Parsing (AST) ---
        Parser parser = new Parser(tokenStream);
        List<AstNode> ast = parser.parseProgram();

        // --- Step 3: Render Original AST ---
        System.out.println("=== ORIGINAL AST ===");
        ast.forEach(node -> System.out.println(" ➤ " + AstRenderer.render(node)));

        // --- Step 4: Symbolic Manipulation (Constant Folding) ---
        List<AstNode> foldedAst = ast.stream()
            .map(AstTransform::foldConstants)
            .toList();
        
        System.out.println("\n=== AFTER CONSTANT FOLDING ===");
        foldedAst.forEach(node -> System.out.println(" ➤ " + AstRenderer.render(node)));

        // --- Step 5: Symbolic Manipulation (Variable Inlining) ---
        List<AstNode> inlinedAst = AstTransform.inlineVariables(foldedAst);
        
        System.out.println("\n=== AFTER VARIABLE INLINING ===");
        inlinedAst.forEach(node -> System.out.println(" ➤ " + AstRenderer.render(node)));

        // --- Step 6: Query AST (Count Nodes, Find Identifiers) ---
        long nodeCount = inlinedAst.stream().mapToLong(AstQuery::countNodes).sum();
        List<String> identifiers = inlinedAst.stream()
            .flatMap(n -> AstQuery.findIdentifiers(n).stream())
            .toList();

        System.out.println("\n=== AST QUERIES ===");
        System.out.println("Total nodes: " + nodeCount);
        System.out.println("Identifiers: " + identifiers);
    }
}


// =============================================================================
// RESULT TYPE: Pure Functional Error Handling
// =============================================================================

public sealed interface Result<T, E> permits Ok, Err {
    boolean isOk();
    boolean isErr();
    T unwrap();
    E unwrapErr();
}

public record Ok<T, E>(T value) implements Result<T, E> {
    public boolean isOk() { return true; }
    public boolean isErr() { return false; }
    public T unwrap() { return value; }
    public E unwrapErr() { throw new IllegalStateException("Not an error"); }
}

public record Err<T, E>(E error) implements Result<T, E> {
    public boolean isOk() { return false; }
    public boolean isErr() { return true; }
    public T unwrap() { throw new IllegalStateException("Not a value"); }
    public E unwrapErr() { return error; }
}

final class ResultUtils {
    public static <T, E> Result<T, E> ok(T value) { return new Ok<>(value); }
    public static <T, E> Result<T, E> err(E error) { return new Err<>(error); }
}