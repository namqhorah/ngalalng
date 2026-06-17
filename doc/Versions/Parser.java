
package Versions;

import java.util.List;
import java.util.ArrayList;


// =============================================================================
// AST NODE HIERARCHY
// Each node represents an abstract concept in the language.
// =============================================================================

/**
 * Base interface for all AST nodes.
 * Every node represents an abstract idea (e.g., declaration, expression).
 */
sealed interface AstNode permits DeclarationNode, AssignmentNode, LiteralNode, IdentifierNode, BinaryOpNode {
    String render(); // For debugging/visualization
}

/**
 * Represents a variable declaration: `let x = 10;`
 */
record DeclarationNode(IdentifierNode identifier, AstNode expression) implements AstNode {
    @Override
    public String render() {
        return "Declaration(identifier=" + identifier.render() + ", expression=" + expression.render() + ")";
    }
}

/**
 * Represents an assignment: `x = 10`
 */
record AssignmentNode(IdentifierNode identifier, AstNode expression) implements AstNode {
    @Override
    public String render() {
        return "Assignment(identifier=" + identifier.render() + ", expression=" + expression.render() + ")";
    }
}

/**
 * Represents a literal value: `10`
 */
record LiteralNode(String value) implements AstNode {
    @Override
    public String render() {
        return "Literal(" + value + ")";
    }
}

/**
 * Represents an identifier: `x`
 */
record IdentifierNode(String name) implements AstNode {
    @Override
    public String render() {
        return "Identifier(" + name + ")";
    }
}

/**
 * Represents a binary operation: `x + 10`
 */
record BinaryOpNode(AstNode left, String operator, AstNode right) implements AstNode {
    @Override
    public String render() {
        return "BinaryOp(left=" + left.render() + ", operator=" + operator + ", right=" + right.render() + ")";
    }
}


// =============================================================================
// PARSER
// Consumes TokenStream and produces an AST (abstract structure).
// =============================================================================

public class Parser {
    private final TokenStream tokens;
    private int current = 0;

    public Parser(TokenStream tokens) {
        this.tokens = tokens;
    }

    // =========================================================================
    // PUBLIC API
    // =========================================================================

    /**
     * Entry point: parse a full program (list of declarations).
     */
    public List<AstNode> parseProgram() {
        List<AstNode> declarations = new ArrayList<>();
        while (!isAtEnd()) {
            declarations.add(parseDeclaration());
        }
        return declarations;
    }

    // =========================================================================
    // GRAMMAR RULES (Recursive Descent)
    // =========================================================================

    /**
     * declaration → "let" IDENTIFIER "=" expression ";"
     */
    private AstNode parseDeclaration() {
        if (!match("KEYWORD", "let")) {
            throw new ParseError(peek(), "Expected 'let' at start of declaration");
        }
        
        Token identifier = consume("IDENTIFIER", "Expected identifier after 'let'");
        consume("OPERATOR_ASSIGN", "=", "Expected '=' after identifier");
        AstNode expression = parseExpression();
        consume("SEPARATOR", ";", "Expected ';' after expression");
        
        return new DeclarationNode(
            new IdentifierNode(identifier.value()),
            expression
        );
    }

    /**
     * expression → literal | identifier | expression "+" expression
     */
    private AstNode parseExpression() {
        return parseAddition();
    }

    /**
     * addition → primary ("+" primary)*
     */
    private AstNode parseAddition() {
        AstNode left = parsePrimary();
        
        while (match("OPERATOR_PLUS", "+")) {
            Token operator = previous();
            AstNode right = parsePrimary();
            left = new BinaryOpNode(left, operator.value(), right);
        }
        
        return left;
    }

    /**
     * primary → INT_LITERAL | IDENTIFIER
     */
    private AstNode parsePrimary() {
        if (match("INT_LITERAL")) {
            return new LiteralNode(previous().value());
        } else if (match("IDENTIFIER")) {
            return new IdentifierNode(previous().value());
        }
        throw new ParseError(peek(), "Expected literal or identifier");
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private boolean match(String type, String value) {
        if (isAtEnd()) return false;
        Token token = peek();
        return token.type().equals(type) && token.value().equals(value);
    }

    private boolean match(String type) {
        if (isAtEnd()) return false;
        Token token = peek();
        return token.type().equals(type);
    }

    private Token consume(String type, String message) {
        if (match(type)) {
            return advance();
        }
        throw new ParseError(peek(), message);
    }

    private Token consume(String type, String value, String message) {
        if (match(type, value)) {
            return advance();
        }
        throw new ParseError(peek(), message);
    }

    private Token advance() {
        if (!isAtEnd()) current++;
        return previous();
    }

    private Token peek() {
        if (isAtEnd()) return new Token("EOF", "");
        return tokens.tokens().get(current);
    }

    private Token previous() {
        return tokens.tokens().get(current - 1);
    }

    private boolean isAtEnd() {
        return current >= tokens.tokens().size();
    }

    // =========================================================================
    // ERROR HANDLING
    // =========================================================================

    static class ParseError extends RuntimeException {
        final Token token;
        ParseError(Token token, String message) {
            super(message + " at " + token.value() + " (" + token.type() + ")");
            this.token = token;
        }
    }
}


// =============================================================================
// EXAMPLE USAGE
// =============================================================================

class ParserExample {
    public static void main(String[] args) {
        String input = "let x = 10; let y = x + 5;";
        Lexer.lex(input); // First, extract lexical structure
        
        // Assume TokenStream is available (you'd need to pass it from Lexer)
        TokenStream tokenStream = new TokenStream(List.of(
            new Token("KEYWORD", "let"),
            new Token("IDENTIFIER", "x"),
            new Token("OPERATOR_ASSIGN", "="),
            new Token("INT_LITERAL", "10"),
            new Token("SEPARATOR", ";"),
            new Token("KEYWORD", "let"),
            new Token("IDENTIFIER", "y"),
            new Token("OPERATOR_ASSIGN", "="),
            new Token("IDENTIFIER", "x"),
            new Token("OPERATOR_PLUS", "+"),
            new Token("INT_LITERAL", "5"),
            new Token("SEPARATOR", ";")
        ));
        
        Parser parser = new Parser(tokenStream);
        List<AstNode> ast = parser.parseProgram();
        
        System.out.println("\n[ABSTRACT STRUCTURE EXTRACTED]");
        for (AstNode node : ast) {
            System.out.println(" ➤ " + node.render());
        }
    }
}