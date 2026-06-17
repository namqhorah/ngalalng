
package Versions;

import java.util.regex.Pattern;



// =============================================================================
// UPDATED LEXER: Returns TokenStream for Parser
// =============================================================================

public class Lexertk {
    // --- Token Patterns (Extended) ---
    private static final Pattern ILLEGAL_CHARACTER =
        Pattern.compile("[^a-zA-Z0-9_=\+\-*/;\s(){}<>!]"); // Added: - * / ( ) { } < > !
    
    private static final Pattern LEXEME_BOUNDARY =
        Pattern.compile(
            "let|if|else|while|\{|\}|\(|\)|[a-zA-Z_][a-zA-Z0-9_]*|\\d+|==|!=|<=|>=|=|;|\\+|\\-|\\*|/"
        );
    
    private static final Pattern VALID_IDENTIFIER = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");
    private static final Pattern VALID_INT_LITERAL = Pattern.compile("^\\d+$");

    // --- Public API: Returns TokenStream ---
    public static Result<TokenStream, String> lexToTokenStream(String scriptInput) {
        return readSource(scriptInput)
            .flatMap(Lexer::validateCharacters)
            .flatMap(Lexer::extractLexemes)
            .flatMap(Lexer::categorizeTokens);
    }

    // --- Stages (Unchanged, but now return Result<TokenStream, String>) ---
    private static Result<SourceCode, String> readSource(String raw) {
        return Result.ofNullable(raw, () -> "Source input is null")
            .map(SourceCode::new)
            .filter(src -> !src.text().isBlank(), () -> "Source input is blank");
    }

    private static Result<CharArray, String> validateCharacters(SourceCode source) {
        Matcher illegal = ILLEGAL_CHARACTER.matcher(source.text());
        if (illegal.find()) {
            return Result.<CharArray, String>err(
                "Illegal character '" + illegal.group() + "' at position " + illegal.start()
            );
        }
        return Result.ok(new CharArray(source.text().toCharArray()));
    }

    private static Result<RawLexemes, String> extractLexemes(CharArray array) {
        try {
            String data = new String(array.characters());
            List<String> fragments = new ArrayList<>();
            Matcher m = LEXEME_BOUNDARY.matcher(data);
            while (m.find()) fragments.add(m.group());
            return Result.ok(new RawLexemes(fragments))
                .filter(rl -> !rl.substrings().isEmpty(), 
                    () -> "No lexeme boundaries found");
        } catch (Exception e) {
            return Result.<RawLexemes, String>err("Lexeme extraction failed: " + e.getMessage());
        }
    }

    private static Result<TokenStream, String> categorizeTokens(RawLexemes lexemes) {
        List<Token> tokens = new ArrayList<>();
        for (String fragment : lexemes.substrings()) {
            Token token = switch (fragment) {
                // Keywords
                case "let"   -> new Token("KEYWORD", "let");
                case "if"    -> new Token("KEYWORD", "if");
                case "else"  -> new Token("KEYWORD", "else");
                case "while" -> new Token("KEYWORD", "while");
                
                // Operators
                case "="    -> new Token("OPERATOR_ASSIGN", "=");
                case "=="   -> new Token("OPERATOR_EQUAL", "==");
                case "!="   -> new Token("OPERATOR_NOT_EQUAL", "!=");
                case "<"    -> new Token("OPERATOR_LESS", "<");
                case ">"    -> new Token("OPERATOR_GREATER", ">");
                case "<="   -> new Token("OPERATOR_LESS_EQUAL", "<=");
                case ">="   -> new Token("OPERATOR_GREATER_EQUAL", ">=");
                case "+"    -> new Token("OPERATOR_PLUS", "+");
                case "-"    -> new Token("OPERATOR_MINUS", "-");
                case "*"    -> new Token("OPERATOR_MULTIPLY", "*");
                case "/"    -> new Token("OPERATOR_DIVIDE", "/");
                
                // Separators
                case ";"    -> new Token("SEPARATOR", ";");
                case "("    -> new Token("PAREN_OPEN", "(");
                case ")"    -> new Token("PAREN_CLOSE", ")");
                case "{"    -> new Token("BRACE_OPEN", "{");
                case "}"    -> new Token("BRACE_CLOSE", "}");
                
                // Literals/Identifiers
                default -> {
                    if (VALID_INT_LITERAL.matcher(fragment).matches())
                        yield new Token("INT_LITERAL", fragment);
                    if (VALID_IDENTIFIER.matcher(fragment).matches())
                        yield new Token("IDENTIFIER", fragment);
                    yield null;
                }
            };
            if (token == null) {
                return Result.<TokenStream, String>err(
                    "Fragment '" + fragment + "' matches no token type"
                );
            }
            tokens.add(token);
        }
        return Result.ok(new TokenStream(tokens))
            .filter(ts -> !ts.tokens().isEmpty(), 
                () -> "TokenStream is empty");
    }

    // --- Debug: Original lex() method (unchanged) ---
    public static void lex(String scriptInput) {
        lexToTokenStream(scriptInput)
            .peek(ts -> {
                System.out.println("━━━ LEXER: SOURCE INPUT ━━━");
                System.out.println("  \"" + scriptInput + "\"");
                System.out.println("\n[LEXICAL STRUCTURE EXTRACTED]");
                ts.tokens().forEach(t ->
                    System.out.println(" ➤ [" + String.format("%-20s", t.type()) + " | '" + t.value() + "']")
                );
            })
            .peekErr(e -> System.out.println("\n[LEXICAL STRUCTURE UNDEFINED]\n  ↳ " + e))
            .fold(
                ts -> "",
                err -> ""
            );
        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    }
}


// =============================================================================
// EXTENDED AST NODES (Added: IfNode, WhileNode, BlockNode, BinaryOpNode for all operators)
// =============================================================================

sealed interface AstNode permits
    DeclarationNode, AssignmentNode, LiteralNode, IdentifierNode, BinaryOpNode, 
    IfNode, WhileNode, BlockNode
{
    String render();
}

record DeclarationNode(IdentifierNode identifier, AstNode expression) implements AstNode {
    public String render() { return "Declaration(" + identifier.render() + ", " + expression.render() + ")"; }
}

record AssignmentNode(IdentifierNode identifier, AstNode expression) implements AstNode {
    public String render() { return "Assignment(" + identifier.render() + ", " + expression.render() + ")"; }
}

record LiteralNode(String value) implements AstNode {
    public String render() { return "Literal(" + value + ")"; }
}

record IdentifierNode(String name) implements AstNode {
    public String render() { return "Identifier(" + name + ")"; }
}

record BinaryOpNode(AstNode left, String operator, AstNode right) implements AstNode {
    public String render() { return "BinaryOp(" + left.render() + ", " + operator + ", " + right.render() + ")"; }
}

// New: If statement
record IfNode(AstNode condition, AstNode thenBranch, AstNode elseBranch) implements AstNode {
    public String render() {
        return "If(condition=" + condition.render() + ", then=" + thenBranch.render() + 
               (elseBranch != null ? ", else=" + elseBranch.render() : ")");
    }
}

// New: While loop
record WhileNode(AstNode condition, AstNode body) implements AstNode {
    public String render() { return "While(condition=" + condition.render() + ", body=" + body.render() + ")"; }
}

// New: Block (for if/while bodies)
record BlockNode(List<AstNode> statements) implements AstNode {
    public String render() {
        StringBuilder sb = new StringBuilder("Block[");
        for (int i = 0; i < statements.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(statements.get(i).render());
        }
        sb.append("]");
        return sb.toString();
    }
}


// =============================================================================
// EXTENDED PARSER: Supports if/while, blocks, and all operators
// =============================================================================

public class Parser {
    private final TokenStream tokens;
    private int current = 0;

    public Parser(TokenStream tokens) {
        this.tokens = tokens;
    }

    // --- Public API ---
    public List<AstNode> parseProgram() {
        List<AstNode> statements = new ArrayList<>();
        while (!isAtEnd()) {
            statements.add(parseStatement());
        }
        return statements;
    }

    // --- Statement Parsing ---
    private AstNode parseStatement() {
        if (match("KEYWORD", "let")) {
            return parseDeclaration();
        } else if (match("KEYWORD", "if")) {
            return parseIfStatement();
        } else if (match("KEYWORD", "while")) {
            return parseWhileStatement();
        } else if (match("BRACE_OPEN")) {
            return parseBlock();
        } else {
            return parseExpressionStatement();
        }
    }

    private AstNode parseDeclaration() {
        consume("KEYWORD", "let", "Expected 'let'");
        Token identifier = consume("IDENTIFIER", "Expected identifier after 'let'");
        consume("OPERATOR_ASSIGN", "=", "Expected '=' after identifier");
        AstNode expression = parseExpression();
        consume("SEPARATOR", ";", "Expected ';' after expression");
        return new DeclarationNode(new IdentifierNode(identifier.value()), expression);
    }

    private AstNode parseIfStatement() {
        consume("KEYWORD", "if", "Expected 'if'");
        consume("PAREN_OPEN", "(", "Expected '(' after 'if'");
        AstNode condition = parseExpression();
        consume("PAREN_CLOSE", ")", "Expected ')' after condition");
        AstNode thenBranch = parseStatement();
        AstNode elseBranch = null;
        if (match("KEYWORD", "else")) {
            consume("KEYWORD", "else", "Expected 'else'");
            elseBranch = parseStatement();
        }
        return new IfNode(condition, thenBranch, elseBranch);
    }

    private AstNode parseWhileStatement() {
        consume("KEYWORD", "while", "Expected 'while'");
        consume("PAREN_OPEN", "(", "Expected '(' after 'while'");
        AstNode condition = parseExpression();
        consume("PAREN_CLOSE", ")", "Expected ')' after condition");
        AstNode body = parseStatement();
        return new WhileNode(condition, body);
    }

    private AstNode parseBlock() {
        consume("BRACE_OPEN", "{", "Expected '{'");
        List<AstNode> statements = new ArrayList<>();
        while (!match("BRACE_CLOSE") && !isAtEnd()) {
            statements.add(parseStatement());
        }
        consume("BRACE_CLOSE", "}", "Expected '}' to close block");
        return new BlockNode(statements);
    }

    private AstNode parseExpressionStatement() {
        AstNode expression = parseExpression();
        if (match("SEPARATOR", ";")) {
            consume("SEPARATOR", ";", "Expected ';' after expression");
        }
        return expression;
    }

    // --- Expression Parsing (Extended with operator precedence) ---
    private AstNode parseExpression() {
        return parseComparison();
    }

    private AstNode parseComparison() {
        AstNode left = parseAddition();
        while (match("OPERATOR_EQUAL", "OPERATOR_NOT_EQUAL", 
                      "OPERATOR_LESS", "OPERATOR_GREATER", 
                      "OPERATOR_LESS_EQUAL", "OPERATOR_GREATER_EQUAL")) {
            Token operator = advance();
            AstNode right = parseAddition();
            left = new BinaryOpNode(left, operator.value(), right);
        }
        return left;
    }

    private AstNode parseAddition() {
        AstNode left = parseMultiplication();
        while (match("OPERATOR_PLUS", "OPERATOR_MINUS")) {
            Token operator = advance();
            AstNode right = parseMultiplication();
            left = new BinaryOpNode(left, operator.value(), right);
        }
        return left;
    }

    private AstNode parseMultiplication() {
        AstNode left = parsePrimary();
        while (match("OPERATOR_MULTIPLY", "OPERATOR_DIVIDE")) {
            Token operator = advance();
            AstNode right = parsePrimary();
            left = new BinaryOpNode(left, operator.value(), right);
        }
        return left;
    }

    private AstNode parsePrimary() {
        if (match("INT_LITERAL")) {
            return new LiteralNode(advance().value());
        } else if (match("IDENTIFIER")) {
            return new IdentifierNode(advance().value());
        } else if (match("PAREN_OPEN")) {
            consume("PAREN_OPEN", "(", "Expected '('");
            AstNode expression = parseExpression();
            consume("PAREN_CLOSE", ")", "Expected ')'");
            return expression;
        }
        throw new ParseError(peek(), "Expected literal, identifier, or '('");
    }

    // --- Helper Methods ---
    private boolean match(String... types) {
        for (String type : types) {
            if (isAtEnd()) return false;
            if (peek().type().equals(type)) return true;
        }
        return false;
    }

    private boolean match(String type, String value) {
        if (isAtEnd()) return false;
        Token token = peek();
        return token.type().equals(type) && token.value().equals(value);
    }

    private Token consume(String type, String value, String message) {
        if (match(type, value)) return advance();
        throw new ParseError(peek(), message);
    }

    private Token consume(String type, String message) {
        if (match(type)) return advance();
        throw new ParseError(peek(), message);
    }

    private Token advance() {
        if (!isAtEnd()) current++;
        return previous();
    }

    private Token peek() {
        return isAtEnd() ? new Token("EOF", "") : tokens.tokens().get(current);
    }

    private Token previous() {
        return tokens.tokens().get(current - 1);
    }

    private boolean isAtEnd() {
        return current >= tokens.tokens().size();
    }

    static class ParseError extends RuntimeException {
        ParseError(Token token, String message) {
            super(message + " at " + token.value() + " (" + token.type() + ")");
        }
    }
}


// =============================================================================
// EXAMPLE: Full Integration
// =============================================================================

class FullExample {
    public static void main(String[] args) {
        String input = 
            "let x = 10; " +
            "let y = x + 5 * 2; " +
            "if (x < y) { let z = x + y; } " +
            "while (x > 0) { x = x - 1; }"
        ;

        // Step 1: Lexing
        Result<TokenStream, String> lexResult = Lexer.lexToTokenStream(input);
        if (lexResult.isErr()) {
            System.err.println("Lexer error: " + lexResult.unwrapErr());
            return;
        }
        TokenStream tokenStream = lexResult.unwrap();

        // Step 2: Parsing
        Parser parser = new Parser(tokenStream);
        List<AstNode> ast = parser.parseProgram();

        // Step 3: Print AST
        System.out.println("\n[ABSTRACT STRUCTURE EXTRACTED]");
        for (AstNode node : ast) {
            System.out.println(" ➤ " + node.render());
        }
    }
}


// =============================================================================
// RESULT TYPE (Assumed from your Lexer)
// =============================================================================

sealed interface Result<T, E> permits Ok, Err {
    boolean isOk();
    boolean isErr();
    T unwrap();
    E unwrapErr();
    <U> Result<U, E> map(Function<T, U> f);
    <U> Result<U, E> flatMap(Function<T, Result<U, E>> f);
    Result<T, E> filter(Predicate<T> predicate, E error);
    <U> Result<U, E> peek(Consumer<T> action);
    <U> Result<T, U> peekErr(Consumer<E> action);
    <U> U fold(Function<T, U> ok, Function<E, U> err);
}

record Ok<T, E>(T value) implements Result<T, E> {
    public boolean isOk() { return true; }
    public boolean isErr() { return false; }
    public T unwrap() { return value; }
    public E unwrapErr() { throw new RuntimeException("Not an error"); }
    public <U> Result<U, E> map(Function<T, U> f) { return new Ok<>(f.apply(value)); }
    public <U> Result<U, E> flatMap(Function<T, Result<U, E>> f) { return f.apply(value); }
    public Result<T, E> filter(Predicate<T> predicate, E error) {
        return predicate.test(value) ? this : new Err<>(error);
    }
    public <U> Result<T, E> peek(Consumer<T> action) { action.accept(value); return this; }
    public <U> Result<T, U> peekErr(Consumer<U> action) { return (Result<T, U>) this; }
    public <U> U fold(Function<T, U> ok, Function<E, U> err) { return ok.apply(value); }
}

record Err<T, E>(E error) implements Result<T, E> {
    public boolean isOk() { return false; }
    public boolean isErr() { return true; }
    public T unwrap() { throw new RuntimeException("Not a value"); }
    public E unwrapErr() { return error; }
    public <U> Result<U, E> map(Function<T, U> f) { return new Err<>(error); }
    public <U> Result<U, E> flatMap(Function<T, Result<U, E>> f) { return new Err<>(error); }
    public Result<T, E> filter(Predicate<T> predicate, E error) { return this; }
    public <U> Result<T, E> peek(Consumer<T> action) { return this; }
    public <U> Result<T, U> peekErr(Consumer<U> action) { action.accept(error); return (Result<T, U>) this; }
    public <U> U fold(Function<T, U> ok, Function<E, U> err) { return err.apply(error); }
}

// --- Helper static methods for Result ---
final class Result {
    public static <T, E> Result<T, E> ok(T value) { return new Ok<>(value); }
    public static <T, E> Result<T, E> err(E error) { return new Err<>(error); }
    public static <T, E> Result<T, E> ofNullable(T value, E error) {
        return value == null ? new Err<>(error) : new Ok<>(value);
    }
    public static <T, E> Result<T, E> tryOf(Supplier<T> supplier, Function<Exception, E> errorMapper) {
        try {
            return new Ok<>(supplier.get());
        } catch (Exception e) {
            return new Err<>(errorMapper.apply(e));
        }
    }
}

// =============================================================================
// DATA CLASSES (Assumed from your Lexer)
// =============================================================================

record SourceCode(String text) {}
record CharArray(char[] characters) {}
record RawLexemes(List<String> substrings) {}
record TokenStream(List<Token> tokens) {}
record Token(String type, String value) {}