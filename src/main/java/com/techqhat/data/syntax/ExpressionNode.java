/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.techqhat.data.syntax;


/**
 * EXPRESSION NODE — A Syntactic Phrase That Evaluates to a Value
 *
 * Sealed: the complete set of expression forms is statically known.
 *
 * Grammar:
 *   Expression ::= Term ('+' Term)*
 *   Term       ::= INT_LITERAL | IDENTIFIER
 */
public sealed interface ExpressionNode extends ASTNode
        permits IntLiteral, Identifier, BinaryExpr {}