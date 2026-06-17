package Versions;


import java.util.*;
import java.util.function.*;

// =============================================================================
// DOMAIN: TOKENS AND AST NODES (Immutable Data Classes)
// =============================================================================

/**
 * Token: Immutable data class representing a lexical unit.
 * Uses record for automatic equals/hashCode/toString.
 */
public record Token(String type, String value) {
    // Factory methods for common tokens (optional, but clean)
    public static Token keyword(String value)    { return new Token("KEYWORD", value); }
    public static Token identifier(String value) { return new Token("IDENTIFIER", value); }
    public static Token intLiteral(String value)  { return new Token("INT_LITERAL", value); }
    public static Token operator(String value)    { return new Token("OPERATOR_" + value.toUpperCase(), value); }
    public static Token separator(String value)   { return new Token("SEPARATOR", value); }
    public static Token eof()                     { return new Token("EOF", ""); }
}


// =============================================================================
// AST NODES: Sealed Hierarchy of Immutable Data Classes
// =============================================================================

/**
 * Base interface for AST nodes.
 * Sealed to restrict subclasses to this file.
 * Uses pattern matching (Java 21+) for clean visitors.
 */
public sealed interface AstNode permits
    DeclarationNode, AssignmentNode, LiteralNode, IdentifierNode, BinaryOpNode,
    IfNode, WhileNode, BlockNode, ExpressionStatementNode
{
    /**
     * Accept a visitor for pattern matching.
     * Enables external traversal/transformation without modifying node classes.
     */
    <T> T accept(AstVisitor<T> visitor);
}


// --- Leaf Nodes ---
public record LiteralNode(String value) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitLiteral(this); }
}

public record IdentifierNode(String name) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitIdentifier(this); }
}


// --- Composite Nodes ---
public record DeclarationNode(IdentifierNode identifier, AstNode expression) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitDeclaration(this); }
}

public record AssignmentNode(IdentifierNode identifier, AstNode expression) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitAssignment(this); }
}

public record BinaryOpNode(AstNode left, String operator, AstNode right) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitBinaryOp(this); }
}

public record IfNode(AstNode condition, AstNode thenBranch, AstNode elseBranch) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitIf(this); }
}

public record WhileNode(AstNode condition, AstNode body) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitWhile(this); }
}

public record BlockNode(List<AstNode> statements) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitBlock(this); }
}

public record ExpressionStatementNode(AstNode expression) implements AstNode {
    @Override public <T> T accept(AstVisitor<T> visitor) { return visitor.visitExpressionStatement(this); }
}


// =============================================================================
// VISITOR PATTERN: Externalize Traversal Logic
// =============================================================================

/**
 * Visitor interface for AST nodes.
 * Uses sealed interface + pattern matching for type safety.
 */
public interface AstVisitor<T> {
    T visitLiteral(LiteralNode node);
    T visitIdentifier(IdentifierNode node);
    T visitDeclaration(DeclarationNode node);
    T visitAssignment(AssignmentNode node);
    T visitBinaryOp(BinaryOpNode node);
    T visitIf(IfNode node);
    T visitWhile(WhileNode node);
    T visitBlock(BlockNode node);
    T visitExpressionStatement(ExpressionStatementNode node);
}


// =============================================================================
// PARSER: Data-Oriented, Functional Style
// =============================================================================

/**
 * Parser: Consumes TokenStream and produces an AST.
 * Uses:
 * - Pattern matching (switch expressions)
 * - Functional decomposition (pure methods, no mutation)
 * - Immutable data structures
 */
public final class Parser {
    private final List<Token> tokens;
    private int current = 0;

    public Parser(TokenStream tokenStream) {
        this.tokens = tokenStream.tokens();
    }

    // --- Public API ---
    public List<AstNode> parseProgram() {
        List<AstNode> statements = new ArrayList<>();
        while (!isAtEnd()) {
            statements.add(parseStatement());
        }
        return List.copyOf(statements); // Immutable list
    }

    // --- Statement Parsing ---
    private AstNode parseStatement() {
        return switch (peek().type()) {
            case "KEYWORD" -> switch (peek().value()) {
                case "let"   -> parseDeclaration();
                case "if"    -> parseIfStatement();
                case "while" -> parseWhileStatement();
                default      -> parseExpressionStatement();
            };
            case "BRACE_OPEN" -> parseBlock();
            default -> parseExpressionStatement();
        };
    }

    private AstNode parseDeclaration() {
        consume("KEYWORD", "let", "Expected 'let'");
        Token identifier = consume("IDENTIFIER", "Expected identifier");
        consume("OPERATOR_ASSIGN", "=", "Expected '='");
        AstNode expression = parseExpression();
        consume("SEPARATOR", ";", "Expected ';'");
        return new DeclarationNode(
            new IdentifierNode(identifier.value()),
            expression
        );
    }

    private AstNode parseIfStatement() {
        consume("KEYWORD", "if", "Expected 'if'");
        consume("PAREN_OPEN", "(", "Expected '('");
        AstNode condition = parseExpression();
        consume("PAREN_CLOSE", ")", "Expected ')'");
        AstNode thenBranch = parseStatement();
        AstNode elseBranch = match("KEYWORD", "else") 
            ? (advance(), parseStatement())
            : null;
        return new IfNode(condition, thenBranch, elseBranch);
    }

    private AstNode parseWhileStatement() {
        consume("KEYWORD", "while", "Expected 'while'");
        consume("PAREN_OPEN", "(", "Expected '('");
        AstNode condition = parseExpression();
        consume("PAREN_CLOSE", ")", "Expected ')'");
        AstNode body = parseStatement();
        return new WhileNode(condition, body);
    }

    private AstNode parseBlock() {
        consume("BRACE_OPEN", "{", "Expected '{'");
        List<AstNode> statements = new ArrayList<>();
        while (!match("BRACE_CLOSE") && !isAtEnd()) {
            statements.add(parseStatement());
        }
        consume("BRACE_CLOSE", "}", "Expected '}'");
        return new BlockNode(List.copyOf(statements));
    }

    private AstNode parseExpressionStatement() {
        AstNode expression = parseExpression();
        if (match("SEPARATOR", ";")) advance();
        return new ExpressionStatementNode(expression);
    }

    // --- Expression Parsing (Precedence Climbing) ---
    private AstNode parseExpression() {
        return parseComparison();
    }

    private AstNode parseComparison() {
        AstNode left = parseAddition();
        while (matchAny("OPERATOR_EQUAL", "OPERATOR_NOT_EQUAL", "OPERATOR_LESS", "OPERATOR_GREATER")) {
            Token operator = advance();
            AstNode right = parseAddition();
            left = new BinaryOpNode(left, operator.value(), right);
        }
        return left;
    }

    private AstNode parseAddition() {
        AstNode left = parseMultiplication();
        while (matchAny("OPERATOR_PLUS", "OPERATOR_MINUS")) {
            Token operator = advance();
            AstNode right = parseMultiplication();
            left = new BinaryOpNode(left, operator.value(), right);
        }
        return left;
    }

    private AstNode parseMultiplication() {
        AstNode left = parsePrimary();
        while (matchAny("OPERATOR_MULTIPLY", "OPERATOR_DIVIDE")) {
            Token operator = advance();
            AstNode right = parsePrimary();
            left = new BinaryOpNode(left, operator.value(), right);
        }
        return left;
    }

    private AstNode parsePrimary() {
        Token token = peek();
        return switch (token.type()) {
            case "INT_LITERAL" -> new LiteralNode(consume("INT_LITERAL").value());
            case "IDENTIFIER"  -> new IdentifierNode(consume("IDENTIFIER").value());
            case "PAREN_OPEN"  -> (consume("PAREN_OPEN"), parseExpression(), consume("PAREN_CLOSE"), 
                                    parseExpression()); // Parenthesized expression
            default -> throw new ParseError(token, "Expected literal, identifier, or '('");
        };
    }

    // --- Helper Methods (Functional Style) ---
    private boolean match(String type, String value) {
        if (isAtEnd()) return false;
        Token token = peek();
        return token.type().equals(type) && token.value().equals(value);
    }

    private boolean match(String type) {
        if (isAtEnd()) return false;
        return peek().type().equals(type);
    }

    private boolean matchAny(String... types) {
        if (isAtEnd()) return false;
        return Arrays.asList(types).contains(peek().type());
    }

    private Token consume(String type, String value, String message) {
        if (match(type, value)) return advance();
        throw new ParseError(peek(), message);
    }

    private Token consume(String type, String message) {
        if (match(type)) return advance();
        throw new ParseError(peek(), message);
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
        return isAtEnd() ? Token.eof() : tokens.get(current);
    }

    private Token previous() {
        return tokens.get(current - 1);
    }

    private boolean isAtEnd() {
        return current >= tokens.size();
    }

    // --- Error Handling ---
    public static class ParseError extends RuntimeException {
        public final Token token;
        public ParseError(Token token, String message) {
            super(message + " at " + token);
            this.token = token;
        }
    }
}


// =============================================================================
// AST VISITOR IMPLEMENTATIONS (Data-Oriented Processing)
// =============================================================================

/**
 * PrettyPrinter: Converts AST to a readable string.
 * Uses visitor pattern for clean separation of concerns.
 */
public final class AstPrettyPrinter implements AstVisitor<String> {
    @Override public String visitLiteral(LiteralNode node) {
        return "Literal(" + node.value() + ")";
    }

    @Override public String visitIdentifier(IdentifierNode node) {
        return "Identifier(" + node.name() + ")";
    }

    @Override public String visitDeclaration(DeclarationNode node) {
        return "Declaration(" + node.identifier().accept(this) + ", " + node.expression().accept(this) + ")";
    }

    @Override public String visitAssignment(AssignmentNode node) {
        return "Assignment(" + node.identifier().accept(this) + ", " + node.expression().accept(this) + ")";
    }

    @Override public String visitBinaryOp(BinaryOpNode node) {
        return "BinaryOp(" + node.left().accept(this) + ", " + node.operator() + ", " + node.right().accept(this) + ")";
    }

    @Override public String visitIf(IfNode node) {
        String elsePart = node.elseBranch() != null 
            ? ", else=" + node.elseBranch().accept(this)
            : "";
        return "If(condition=" + node.condition().accept(this) + 
               ", then=" + node.thenBranch().accept(this) + elsePart + ")";
    }

    @Override public String visitWhile(WhileNode node) {
        return "While(condition=" + node.condition().accept(this) + 
               ", body=" + node.body().accept(this) + ")";
    }

    @Override public String visitBlock(BlockNode node) {
        return "Block[" + node.statements().stream()
            .map(stmt -> stmt.accept(this))
            .collect(Collectors.joining(", ")) + "]";
    }

    @Override public String visitExpressionStatement(ExpressionStatementNode node) {
        return "ExpressionStatement(" + node.expression().accept(this) + ")";
    }
}


// =============================================================================
// EXAMPLE: Full Pipeline with Modern Java
// =============================================================================

public final class PipelineExample {
    public static void main(String[] args) {
        // Input program
        String input = """
            let x = 10;
            let y = x + 5 * 2;
            if (x < y) {
                let z = x + y;
            }
            while (x > 0) {
                x = x - 1;
            }
        """;

        // Step 1: Lexing (assume Lexer.lexToTokenStream is implemented)
        Result<TokenStream, String> lexResult = Lexer.lexToTokenStream(input.trim());
        if (lexResult.isErr()) {
            System.err.println("Lexer error: " + lexResult.unwrapErr());
            return;
        }

        // Step 2: Parsing
        Parser parser = new Parser(lexResult.unwrap());
        List<AstNode> ast = parser.parseProgram();

        // Step 3: Pretty-print the AST
        AstPrettyPrinter printer = new AstPrettyPrinter();
        System.out.println("[ABSTRACT STRUCTURE EXTRACTED]");
        ast.forEach(node -> System.out.println(" ➤ " + node.accept(printer)));

        // Step 4: Data-oriented processing (e.g., count nodes)
        long nodeCount = ast.stream()
            .mapToLong(node -> countNodes(node))
            .sum();
        System.out.println("\nTotal AST nodes: " + nodeCount);
    }

    // Recursive node counter (data-oriented traversal)
    private static long countNodes(AstNode node) {
        return switch (node) {
            case LiteralNode __ -> 1;
            case IdentifierNode __ -> 1;
            case DeclarationNode d -> 1 + countNodes(d.identifier()) + countNodes(d.expression());
            case AssignmentNode a -> 1 + countNodes(a.identifier()) + countNodes(a.expression());
            case BinaryOpNode b -> 1 + countNodes(b.left()) + countNodes(b.right());
            case IfNode i -> 1 + countNodes(i.condition()) + countNodes(i.thenBranch()) + 
                              (i.elseBranch() != null ? countNodes(i.elseBranch()) : 0);
            case WhileNode w -> 1 + countNodes(w.condition()) + countNodes(w.body());
            case BlockNode b -> 1 + b.statements().stream().mapToLong(PipelineExample::countNodes).sum();
            case ExpressionStatementNode e -> 1 + countNodes(e.expression());
            default -> 1; // Should never happen due to sealed interface
        };
    }
}


// =============================================================================
// UTILITY: Result Type (Functional Error Handling)
// =============================================================================

public sealed interface Result<T, E> permits Ok, Err {
    boolean isOk();
    boolean isErr();
    T unwrap();
    E unwrapErr();
    <U> Result<U, E> map(Function<T, U> mapper);
    <U> Result<U, E> flatMap(Function<T, Result<U, E>> mapper);
    Result<T, E> filter(Predicate<T> predicate, E error);
}

public record Ok<T, E>(T value) implements Result<T, E> {
    public boolean isOk() { return true; }
    public boolean isErr() { return false; }
    public T unwrap() { return value; }
    public E unwrapErr() { throw new IllegalStateException("Not an error"); }
    public <U> Result<U, E> map(Function<T, U> mapper) { return new Ok<>(mapper.apply(value)); }
    public <U> Result<U, E> flatMap(Function<T, Result<U, E>> mapper) { return mapper.apply(value); }
    public Result<T, E> filter(Predicate<T> predicate, E error) {
        return predicate.test(value) ? this : new Err<>(error);
    }
}

public record Err<T, E>(E error) implements Result<T, E> {
    public boolean isOk() { return false; }
    public boolean isErr() { return true; }
    public T unwrap() { throw new IllegalStateException("Not a value: " + error); }
    public E unwrapErr() { return error; }
    public <U> Result<U, E> map(Function<T, U> mapper) { return new Err<>(error); }
    public <U> Result<U, E> flatMap(Function<T, Result<U, E>> mapper) { return new Err<>(error); }
    public Result<T, E> filter(Predicate<T> predicate, E error) { return this; }
}

final class ResultUtils {
    public static <T, E> Result<T, E> ok(T value) { return new Ok<>(value); }
    public static <T, E> Result<T, E> err(E error) { return new Err<>(error); }
    public static <T, E> Result<T, E> ofNullable(T value, E error) {
        return value == null ? new Err<>(error) : new Ok<>(value);
    }
}