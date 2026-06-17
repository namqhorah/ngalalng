///*
// * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
// * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
// */
//package com.techqhat;
//
///**
// *
// * @author yathur
// */
//import java.util.function.Function;
//
//public sealed interface Result<V, E> permits Ok, Err {
//    <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper);
//    <R> Result<R, E> map(Function<? super V, ? extends R> mapper);
//    V orElse(V defaultValue);
//}
//
//record Ok<V, E>(V value) implements Result<V, E> {
//    @Override
//    public <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper) {
//        return mapper.apply(value);
//    }
//    @Override
//    public <R> Result<R, E> map(Function<? super V, ? extends R> mapper) {
//        return new Ok<>(mapper.apply(value));
//    }
//    @Override
//    public V orElse(V defaultValue) {
//        return value;
//    }
//}
//
//@SuppressWarnings("unchecked")
//record Err<V, E>(E error) implements Result<V, E> {
//    @Override
//    public <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper) {
//        return (Result<R, E>) this;
//    }
//    @Override
//    public <R> Result<R, E> map(Function<? super V, ? extends R> mapper) {
//        return (Result<R, E>) this;
//    }
//    @Override
//    public V orElse(V defaultValue) {
//        return defaultValue;
//    }
//}