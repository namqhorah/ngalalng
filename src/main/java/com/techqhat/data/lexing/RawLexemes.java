package com.techqhat.data.lexing;

import java.util.List;

/**
 * STRUCTURAL DEPTH 2 — Lexeme Fragments
 *
 * The character stream has been segmented into discrete substrings,
 * each of which corresponds to a recognisable surface form of the language.
 * Structure extracted: token boundaries.
 * Structure still latent: token types and their grammatical role.
 */
public record RawLexemes(List<String> substrings) {}