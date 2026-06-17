/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.techqhat.data.syntax;


/**
 * AST NODE — Root of the Syntactic Structure Hierarchy
 *
 * The AST is the data representation of the abstract idea being expressed
 * in source code, completely free of surface syntax. Keywords, punctuation,
 * and whitespace do not appear here — only structural meaning survives.
 *
 * Sealed: the complete set of possible node forms is statically known.
 * Pattern matching over this hierarchy is exhaustive and compiler-verified.
 *
 *   ASTNode
 *     ├── ProgramNode        — the complete program (pipeline output contract)
 *     ├── StatementNode      — a phrase that performs an action
 *     │     └── LetStatement — variable binding: name ← expression
 *     └── ExpressionNode     — a phrase that evaluates to a value
 *           ├── IntLiteral   — a concrete integer
 *           ├── Identifier   — a reference to a named binding
 *           └── BinaryExpr   — a binary operation on two sub-expressions
 */
public sealed interface ASTNode permits ProgramNode, StatementNode, ExpressionNode {}