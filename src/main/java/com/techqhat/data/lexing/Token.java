package com.techqhat.data.lexing;

/**
 * STRUCTURAL ATOM — A Typed Token
 *
 * The smallest unit of lexical structure. A fragment that has been
 * bound to its domain type within the language's vocabulary.
 * This is the atom from which all higher structure is composed.
 */
public record Token(String type, String value) {}