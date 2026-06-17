package com.techqhat.data.syntax;

/**
 * OPERATOR — The Enumerated Set of Binary Operators
 *
 * An enum, not a string. Operator identity is a closed structural property
 * of the language. Pattern matching on Operator is exhaustive and
 * compiler-verified — the set of operators cannot silently expand.
 */
public enum Operator {
    PLUS;

    /**
     * Bridge from token value to Operator domain type.
     * Used once during parsing; after this point only Operator exists.
     */
    public static Operator fromTokenValue(String value) {
        return switch (value) {
            case "+" -> PLUS;
            default  -> throw new IllegalArgumentException(
                "No Operator maps to token value: '" + value + "'"
            );
        };
    }
}