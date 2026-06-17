/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.techqhat.data.syntax;

/**
 * INT LITERAL — A Concrete Integer Value
 *
 * The surface string (e.g. "42") has been parsed and converted to its
 * actual integer value. The string representation no longer exists here —
 * only the value it denoted survives.
 */
public record IntLiteral(int value) implements ExpressionNode {}