/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.techqhat.data.syntax;


/**
 * IDENTIFIER — A Reference to a Named Binding
 *
 * Represents the abstract idea: "evaluate whatever value is bound to this name."
 * Whether the binding actually exists is a semantic question — not answered here.
 */
public record Identifier(String name) implements ExpressionNode {}