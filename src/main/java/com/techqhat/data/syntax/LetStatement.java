/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.techqhat.data.syntax;

/**
 * LET STATEMENT — A Variable Binding Declaration
 *
 * Represents the abstract idea: "bind this name to this value."
 *
 * The surface tokens 'let', '=', and ';' have been consumed and erased.
 * They were structural signposts that helped locate this idea in the token
 * stream — they carry no abstract meaning and do not appear here.
 *
 * Grammar (surface):  'let' IDENTIFIER '=' Expression ';'
 * Structure (abstract): identifier ← value
 *
 *   identifier — the name being bound
 *   value      — the expression whose result is bound to that name
 */
public record LetStatement(String identifier, ExpressionNode value)
        implements StatementNode {}