package com.techqhat.data.syntax;

/**
 * BINARY EXPRESSION — A Binary Operation on Two Sub-Expressions
 *
 * Represents the abstract idea: "apply this operator to these two values."
 * Left-associative:  a + b + c  →  BinaryExpr(BinaryExpr(a, PLUS, b), PLUS, c)
 *
 * The '+' token has been consumed. Operator identity is now a typed
 * structural property of the node, not a free-form string value.
 */
public record BinaryExpr(ExpressionNode left, Operator operator, ExpressionNode right)
        implements ExpressionNode {}