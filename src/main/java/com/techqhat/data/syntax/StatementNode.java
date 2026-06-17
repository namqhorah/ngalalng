/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.techqhat.data.syntax;

/**
 * STATEMENT NODE — A Syntactic Phrase That Performs an Action
 *
 * Sealed: the complete set of statement forms is statically known.
 * Admits only LetStatement in this language revision.
 *
 * Grammar:
 *   Statement ::= LetStatement
 */
public sealed interface StatementNode extends ASTNode permits LetStatement {}