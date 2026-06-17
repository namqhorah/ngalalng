package com.techqhat.data.lexing;

/**
 * STRUCTURAL DEPTH 1 — Alphabet-Validated Character Sequence
 *
 * The same characters as SourceCode, but now carrying the guarantee
 * that every character belongs to the language's defined alphabet.
 * Structure extracted: the character set is known and bounded.
 * Structure still latent: token boundaries, types, grammar.
 */
public record CharArray(char[] characters) {}