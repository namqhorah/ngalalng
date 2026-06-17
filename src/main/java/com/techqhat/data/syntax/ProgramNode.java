/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.techqhat.data.syntax;
import java.util.List;

/**
 * PROGRAM NODE — The Complete Syntactic Structure
 *
 * Structural Depth 3 (Parser Output Contract / Semantic Analyzer Input Contract)
 *
 * The root of the AST. An ordered sequence of top-level statements that
 * constitute the program. This is the total result of syntactic analysis.
 *
 * Structure encoded:  the program is a sequence of statements.
 * Structure latent:   name resolution, type soundness, meaning.
 */
public record ProgramNode(List<StatementNode> statements) implements ASTNode {}