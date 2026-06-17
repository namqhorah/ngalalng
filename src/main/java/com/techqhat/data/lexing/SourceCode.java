package com.techqhat.data.lexing;

/**
 * STRUCTURAL DEPTH 0 — Raw Source
 *
 * The source text as the language received it: a flat sequence of characters
 * with no structure yet imposed. This is the entry point of all analysis.
 * No unit below this level exists; no structure has been extracted yet.
 */
public record SourceCode(String text) {}