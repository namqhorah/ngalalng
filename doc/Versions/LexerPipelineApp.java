//import java.util.ArrayList;
//import java.util.List;
//import java.util.function.Function;
//
//// ==========================================
//// THE SMART RAILWAY CONTAINER (THE MONAD)
//// ==========================================
//sealed interface Result<V, E> permits Ok, Err {
//    <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper);
//    <R> Result<R, E> map(Function<? super V, ? extends R> mapper);
//    V orElse(V defaultValue);
//}
//
//record Ok<V, E>(V value) implements Result<V, E> {
//    @Override
//    public <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper) {
//        return mapper.apply(value);
//    }
//    @Override
//    public <R> Result<R, E> map(Function<? super V, ? extends R> mapper) {
//        return new Ok<>(mapper.apply(value));
//    }
//    @Override
//    public V orElse(V defaultValue) {
//        return value;
//    }
//}
//
//@SuppressWarnings("unchecked")
//record Err<V, E>(E error) implements Result<V, E> {
//    @Override
//    public <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper) {
//        return (Result<R, E>) this; // Short-circuit!
//    }
//    @Override
//    public <R> Result<R, E> map(Function<? super V, ? extends R> mapper) {
//        return (Result<R, E>) this; // Short-circuit!
//    }
//    @Override
//    public V orElse(V defaultValue) {
//        return defaultValue;
//    }
//}
//
//// ==========================================
//// TOPOLOGICAL LEXICAL SHAPES (DATA ONLY)
//// ==========================================
//record SourceCode(String text) {}
//record CharArray(char[] characters) {}
//record RawLexemes(List<String> substrings) {}
//record Token(String type, String value) {}
//record TokenStream(List<Token> tokens) {}
//
//// ==========================================
//// THE LEXICAL ANALYSIS PROCESSING PIPELINE
//// ==========================================
//class LexerPipeline {
//
//    // Step 1: Ingest and validate the source code encoding
//    public static Result<SourceCode, String> readSource(String raw) {
//        if (raw == null || raw.isBlank()) return new Err<>("LEXER_ERR: Source code is empty.");
//        return new Ok<>(new SourceCode(raw));
//    }
//
//    // Step 2: Scan for illegal system characters before breaking down words
//    public static Result<CharArray, String> validateCharacters(SourceCode source) {
//        if (source.text().contains("@") || source.text().contains("#")) {
//            return new Err<>("LEXER_ERR: Illegal character detected in character stream.");
//        }
//        return new Ok<>(new CharArray(source.text().toCharArray()));
//    }
//
//    // Step 3: Group the validated characters into raw string lexemes (whitespace splitting)
//    public static Result<RawLexemes, String> extractLexemes(CharArray array) {
//        String data = new String(array.characters());
//        // Clean up formatting and isolate punctuation elements
//        String normalized = data.replace(";", " ; ").replace("=", " = ");
//        List<String> words = new java.util.ArrayList<>();
//        
//        for (String slice : normalized.split("\\s+")) {
//            if (!slice.isBlank()) words.add(slice);
//        }
//        return new Ok<>(new RawLexemes(words));
//    }
//
//    // Step 4: Map raw lexeme text to formal architectural Tokens
//    public static Result<TokenStream, String> categorizeTokens(RawLexemes lexemes) {
//        List<Token> processedTokens = new ArrayList<>();
//        
//        for (String chunk : lexemes.substrings()) {
//            Token token = switch (chunk) {
//                case "let" -> new Token("KEYWORD", "let");
//                case "="   -> new Token("OPERATOR_ASSIGN", "=");
//                case ";"   -> new Token("SEPARATOR", ";");
//                default -> {
//                    if (chunk.matches("\\d+")) yield new Token("INT_LITERAL", chunk);
//                    if (chunk.matches("[a-zA-Z_][a-zA-Z0-9_]*")) yield new Token("IDENTIFIER", chunk);
//                    yield null; // Unidentified shape
//                }
//            };
//            
//            if (token == null) {
//                return new Err<>("LEXER_ERR: Broken lexeme identifier structural grammar: '" + chunk + "'");
//            }
//            processedTokens.add(token);
//        }
//        return new Ok<>(new TokenStream(processedTokens));
//    }
//}
//
//// ==========================================
//// EXECUTION UNIT
//// ==========================================
//public class LexerPipelineApp {
//
//    public static void runLexer(String script) {
//        System.out.println("Input: \"" + script + "\"");
//
//        // Executing your exact pipeline pattern purely inside the Lexer
//        TokenStream result = LexerPipeline.readSource(script)
//            .flatMap(LexerPipeline::validateCharacters) // Step 2
//            .flatMap(LexerPipeline::extractLexemes)      // Step 3
//            .flatMap(LexerPipeline::categorizeTokens)    // Step 4
//            .orElse(new TokenStream(List.of(new Token("ERROR_TOKEN", "HALT"))));
//
//        // Print final token array layout
//        System.out.println("Output Stream Layout:");
//        for (Token t : result.tokens()) {
//            System.out.println("  ↳ [" + t.type() + " : '" + t.value() + "']");
//        }
//        System.out.println();
//    }
//
//    public static void main(String[] args) {
//        // Run 1: Valid Lexical Flow
//        runLexer("let x = 42;");
//
//        // Run 2: Crashes at Step 2 (Validation stage checks individual characters)
//        runLexer("let x = @42;");
//
//        // Run 3: Crashes at Step 4 (Categorization engine cannot find structural type match)
//        runLexer("let 99x = 42;"); 
//    }
//}