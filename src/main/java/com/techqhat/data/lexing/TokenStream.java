package com.techqhat.data.lexing;

import java.util.List;

/**
 * STRUCTURAL DEPTH 3 — Lexical Structure  (Lexer Output Contract)
 *
 * The complete lexical structure of the source program: an ordered
 * sequence of typed tokens. This is the total output of the Lexer
 * compute unit and the total input contract of the Parser compute unit.
 *
 * At this depth, the source is no longer characters or fragments —
 * it is a typed vocabulary sequence ready for grammatical analysis.
 *
 * Structure extracted: token types, token boundaries, token ordering.
 * Structure still latent: phrase structure, grammar, meaning.
 */
public record TokenStream(List<Token> tokens) {}