package com.techqhat;

import com.techqhat.compute.Lexer;

/**
 * Hello world!
 */
public class App {
    public static void main(String[] args) {
// TEST 1: The Classic Happy Path
        System.out.println("[TEST 1] Scenario: Clean formatting with explicit spacing");
        Lexer.lex("let age = 2026 ;");

        // TEST 2: The Space-Agnostic Challenge
        // Traditional lexers choke here without manual spacing. Our regex handles it perfectly.
        System.out.println("[TEST 2] Scenario: Compressed formatting (No spacing around operators)");
        Lexer.lex("let age=2026;");

        // TEST 3: Complex Valid Identifiers
        System.out.println("[TEST 3] Scenario: Complex snake_case variable identifiers");
        Lexer.lex("let user_birth_year = 1995 ;");

        // TEST 4: Character Contamination (The Err Track intercept)
        System.out.println("[TEST 4] Scenario: Illegal rogue character input ('@')");
        Lexer.lex("let price = @100 ;");

        // TEST 5: Lexical Structural Malformation
        // '2026age' starts with digits but has characters; it is neither an Int nor an Identifier!
        System.out.println("[TEST 5] Scenario: Broken identifier structural grammar definition");
        Lexer.lex("let 2026age = 30 ;");

        // TEST 6: Defensive Boundary Check
        System.out.println("[TEST 6] Scenario: Empty string blank source entry check");
        Lexer.lex("   ");

        System.out.println("==================================================");
        System.out.println("TEST MATRIX EXECUTION COMPLETE                     ");
        System.out.println("==================================================");
    }
}
