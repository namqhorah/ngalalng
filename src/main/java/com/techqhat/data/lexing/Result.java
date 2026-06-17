package com.techqhat.data.lexing;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.Optional;

/**
 * RESULT — The Transport Medium of the Compute Pipeline
 *
 * Every stage in the Lexer (and future Parser, Analyzer) produces and consumes
 * this type. It is the formal contract between data processors.
 *
 * Sealed: only Ok and Err can ever exist. The type system enforces exhaustive
 * handling at every switch/pattern-match site.
 *
 * V — the value type when the data is well-formed and processable E — the error
 * type when a stage rejects the data stream
 */
public sealed interface Result<V, E> permits Ok, Err {

    // =========================================================================
    // CORE PIPELINE OPERATIONS
    // =========================================================================
    /**
     * FLAT-MAP: The primary pipeline connector. Ok → applies the next stage
     * function, which itself returns a Result Err → short-circuits; the next
     * stage is never invoked
     *
     * This is what makes the chain in Lexer.lex() work:
     * readSource(...).flatMap(::validateCharacters).flatMap(::extractLexemes)...
     *
     * @param <R>
     * @param mapper
     * @return
     */
    <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper);

    /**
     * MAP: Transform the value inside Ok without changing the railway track. Ok
     * → wraps the mapped value back in Ok Err → passes through untouched
     *
     * Use when a transformation is total (never fails), so you stay on Ok
     * track. Example: map(String::toUpperCase) — cannot fail.
     *
     * @param <R>
     * @param mapper
     * @return
     */
    <R> Result<R, E> map(Function<? super V, ? extends R> mapper);

    /**
     * MAP-ERR: Transform the error inside Err. Ok → passes through untouched
     * Err → wraps the mapped error back in Err
     *
     * Use to re-classify or enrich error messages as they propagate upstream.
     * Example: .mapErr(e -> "STAGE_3: " + e)
     *
     * @param <F>
     * @param mapper
     * @return
     */
    <F> Result<V, F> mapErr(Function<? super E, ? extends F> mapper);

    /**
     * OR-ELSE: Terminal extraction with a default value. Ok → returns the
     * actual value Err → returns the provided fallback
     *
     * Used at the end of a pipeline to materialise a concrete result.
     *
     * @param defaultValue
     * @return
     */
    V orElse(V defaultValue);

    /**
     * OR-ELSE-GET: Lazy terminal extraction. Like orElse but the fallback is
     * computed only if needed. Avoids constructing expensive default objects on
     * the happy path.
     *
     * @param supplier
     * @return
     */
    V orElseGet(Supplier<? extends V> supplier);

    /**
     * OR-ELSE-THROW: Terminal extraction that promotes Err to an exception. Ok
     * → returns the value Err → throws the exception produced by the mapper
     *
     * Use at integration boundaries where the caller expects exceptions, not
     * Result types (e.g., a JUnit test or a legacy API consumer).
     *
     * @param <X>
     * @param exceptionMapper
     * @return
     * @throws X
     */
    <X extends Throwable> V orElseThrow(Function<? super E, ? extends X> exceptionMapper) throws X;

    /**
     * RECOVER: Attempt to heal an Err back onto the Ok track. Ok → passes
     * through untouched Err → applies the recovery function; if recovery
     * succeeds, back to Ok
     *
     * Example: try an alternate parse strategy when the first fails.
     *
     * @param recovery
     * @return
     */
    Result<V, E> recover(Function<? super E, ? extends Result<V, E>> recovery);

    /**
     * FILTER: Conditionally demote an Ok to Err based on its value. Ok → if
     * predicate passes, stays Ok; else becomes Err(errorSupplier.get()) Err →
     * passes through untouched
     *
     * Use to enforce domain invariants mid-pipeline without breaking the chain.
     * Example: .filter(stream -> !stream.tokens().isEmpty(), () -> "Empty token
     * stream")
     *
     * @param predicate
     * @param errorSupplier
     * @return
     */
    Result<V, E> filter(Predicate<? super V> predicate, Supplier<? extends E> errorSupplier);

    /**
     * FOLD: Collapse both tracks into a single value type R. Ok → applies
     * okMapper to the value Err → applies errMapper to the error
     *
     * The universal terminal operation. Forces exhaustive handling. Example
     * use: fold(TokenStream::toString, err -> "FAILED: " + err)
     *
     * @param <R>
     * @param okMapper
     * @param errMapper
     * @return
     */
    <R> R fold(Function<? super V, ? extends R> okMapper,
            Function<? super E, ? extends R> errMapper);

    /**
     * PEEK: Observe the Ok value without altering the pipeline. Ok → invokes
     * the consumer for side effects (logging, metrics), then passes through Err
     * → passes through untouched
     *
     * The sanctioned hook for logging inside an otherwise pure pipeline.
     * Example: .peek(cs -> log.debug("CharArray size: {}",
     * cs.characters().length))
     *
     * @param consumer
     * @return
     */
    Result<V, E> peek(Consumer<? super V> consumer);

    /**
     * PEEK-ERR: Observe the Err value without altering the pipeline. Ok →
     * passes through untouched Err → invokes the consumer (log the error), then
     * short-circuits as before
     *
     * @param consumer
     * @return
     */
    Result<V, E> peekErr(Consumer<? super E> consumer);

    /**
     * IS-OK / IS-ERR: Structural interrogation without extraction. Use in
     * conditional logic, tests, or router stages.
     *
     * @return
     */
    boolean isOk();

    boolean isErr();

    /**
     * This is to support lazy evaluations compute only on demand
     *
     * @param <R>
     * @param mapperSupplier
     * @return
     */
    //    // Lazy map: Supplier<Function> is only evaluated if Ok
    //    <R> Result<R, E> mapLazy(Supplier<Function<? super V, ? extends R>> mapperSupplier);
    //
    //    // Lazy flatMap: Supplier<Function> is only evaluated if Ok
    //    <R> Result<R, E> flatMapLazy(Supplier<Function<? super V, ? extends Result<R, E>>> mapperSupplier);
    // =============================================================================
// LAZY OPERATIONS: No unwrap(), no isOk() — pure record-based dispatch
// =============================================================================
    /**
     * Lazy map: mapperSupplier is ONLY invoked if this is Ok. The Ok record
     * accesses its value directly (no unwrap).
     * @param <R>
     * @param mapperSupplier
     * @return 
     */
    <R> Result<R, E> mapLazy(Supplier<Function<? super V, ? extends R>> mapperSupplier);

    /**
     * Lazy flatMap: mapperSupplier is ONLY invoked if this is Ok. The Ok record
     * accesses its value directly (no unwrap).
     * @param <R>
     * @param mapperSupplier
     * @return 
     */
    <R> Result<R, E> flatMapLazy(Supplier<Function<? super V, ? extends Result<R, E>>> mapperSupplier);

    /**
     * TO-OPTIONAL: Bridge to the Java stdlib Optional ecosystem. Ok →
     * Optional.of(value) Err → Optional.empty()
     *
     * Use at API boundaries where Optional is the expected contract.
     *
     * @return
     */
    Optional<V> toOptional();

    // =========================================================================
    // STATIC FACTORY CONSTRUCTORS
    // =========================================================================
    static <V, E> Result<V, E> ok(V value) {
        return new Ok<>(value);
    }

    static <V, E> Result<V, E> err(E error) {
        return new Err<>(error);
    }

    /**
     * OF-NULLABLE: Lift a potentially-null value into the Result type. Non-null
     * → Ok(value) null → Err(errorSupplier.get())
     *
     * @param <V>
     * @param <E>
     * @param value
     * @param errorSupplier
     * @return
     */
    static <V, E> Result<V, E> ofNullable(V value, Supplier<? extends E> errorSupplier) {
        return value != null ? new Ok<>(value) : new Err<>(errorSupplier.get());
    }

    /**
     * FROM-OPTIONAL: Promote an Optional into the Result railway.
     */
    static <V, E> Result<V, E> fromOptional(Optional<V> optional, Supplier<? extends E> errorSupplier) {
        return optional.map(Result::<V, E>ok).orElseGet(() -> Result.err(errorSupplier.get()));
    }

    /**
     * TRY-OF: Wrap a throwing computation into the Result railway. Success →
     * Ok(value) Throws → Err(exceptionMapper.apply(throwable))
     *
     * The bridge between exception-based Java APIs and the pipeline model.
     * Example: Result.tryOf(() -> Integer.parseInt(raw), Throwable::getMessage)
     *
     * @param <V>
     * @param <E>
     * @param supplier
     * @return
     */
    static <V, E> Result<V, E> tryOf(ThrowingSupplier<V> supplier,
            Function<Throwable, E> exceptionMapper) {
        try {
            return new Ok<>(supplier.get());
        } catch (Throwable t) {
            return new Err<>(exceptionMapper.apply(t));
        }
    }

    // Functional interface for tryOf
    @FunctionalInterface
    interface ThrowingSupplier<V> {

        V get() throws Throwable;
    }
}

// =========================================================================
// OK — The Live Wire
// =========================================================================
record Ok<V, E>(V value) implements Result<V, E> {

    @Override
    public <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper) {
        return mapper.apply(value);
    }

    @Override
    public <R> Result<R, E> map(Function<? super V, ? extends R> mapper) {
        return new Ok<>(mapper.apply(value));
    }

    @Override
    public <F> Result<V, F> mapErr(Function<? super E, ? extends F> mapper) {
        return new Ok<>(value); // No error to map; passes straight through
    }

    @Override
    public V orElse(V defaultValue) {
        return value;
    }

    @Override
    public V orElseGet(Supplier<? extends V> supplier) {
        return value; // Supplier is never invoked on the Ok track
    }

    @Override
    public <X extends Throwable> V orElseThrow(Function<? super E, ? extends X> exceptionMapper) {
        return value; // Nothing to throw; value is present
    }

    @Override
    public Result<V, E> recover(Function<? super E, ? extends Result<V, E>> recovery) {
        return this; // Already on Ok track; no recovery needed
    }

    @Override
    public Result<V, E> filter(Predicate<? super V> predicate, Supplier<? extends E> errorSupplier) {
        return predicate.test(value) ? this : new Err<>(errorSupplier.get());
    }

    @Override
    public <R> R fold(Function<? super V, ? extends R> okMapper,
            Function<? super E, ? extends R> errMapper) {
        return okMapper.apply(value);
    }

    @Override
    public Result<V, E> peek(Consumer<? super V> consumer) {
        consumer.accept(value); // Side-effect (logging etc.) then pass through
        return this;
    }

    @Override
    public Result<V, E> peekErr(Consumer<? super E> consumer) {
        return this; // No error to observe
    }

    @Override
    public boolean isOk() {
        return true;
    }

    @Override
    public boolean isErr() {
        return false;
    }

    @Override
    public Optional<V> toOptional() {
        return Optional.of(value);
    }
    
     @Override
    public <R> Result<R, E> mapLazy(Supplier<Function<? super V, ? extends R>> mapperSupplier) {
        // Directly use the `value` field — no unwrap(), no isOk()
        return new Ok<>(mapperSupplier.get().apply(value));
    }

    @Override
    public <R> Result<R, E> flatMapLazy(Supplier<Function<? super V, ? extends Result<R, E>>> mapperSupplier) {
        // Directly use the `value` field — no unwrap(), no isOk()
        return mapperSupplier.get().apply(value);
    }
}

// =========================================================================
// ERR — The Dead Short / Short-Circuit Track
// =========================================================================
@SuppressWarnings("unchecked")
record Err<V, E>(E error) implements Result<V, E> {

    @Override
    public <R> Result<R, E> flatMap(Function<? super V, ? extends Result<R, E>> mapper) {
        return (Result<R, E>) this; // Stage function never invoked; error propagates
    }

    @Override
    public <R> Result<R, E> map(Function<? super V, ? extends R> mapper) {
        return (Result<R, E>) this; // Transformation never invoked
    }

    @Override
    public <F> Result<V, F> mapErr(Function<? super E, ? extends F> mapper) {
        return new Err<>(mapper.apply(error)); // Error IS mapped; re-wrapped in new Err
    }

    @Override
    public V orElse(V defaultValue) {
        return defaultValue;
    }

    @Override
    public V orElseGet(Supplier<? extends V> supplier) {
        return supplier.get(); // Supplier IS invoked; default materialises now
    }

    @Override
    public <X extends Throwable> V orElseThrow(Function<? super E, ? extends X> exceptionMapper) throws X {
        throw exceptionMapper.apply(error);
    }

    @Override
    public Result<V, E> recover(Function<? super E, ? extends Result<V, E>> recovery) {
        return recovery.apply(error); // Attempt to jump back to Ok track
    }

    @Override
    public Result<V, E> filter(Predicate<? super V> predicate, Supplier<? extends E> errorSupplier) {
        return this; // Already Err; filter has no target to test
    }

    @Override
    public <R> R fold(Function<? super V, ? extends R> okMapper,
            Function<? super E, ? extends R> errMapper) {
        return errMapper.apply(error);
    }

    @Override
    public Result<V, E> peek(Consumer<? super V> consumer) {
        return this; // No value to observe
    }

    @Override
    public Result<V, E> peekErr(Consumer<? super E> consumer) {
        consumer.accept(error); // Error IS observed; still short-circuits downstream
        return this;
    }

    @Override
    public boolean isOk() {
        return false;
    }

    @Override
    public boolean isErr() {
        return true;
    }

    @Override
    public Optional<V> toOptional() {
        return Optional.empty();
    }
    
     @Override
    public <R> Result<R, E> mapLazy(Supplier<Function<? super V, ? extends R>> mapperSupplier) {
        // No unwrap(), no isOk() — just return this (cast is safe due to sealed type)
        @SuppressWarnings("unchecked")
        Result<R, E> self = (Result<R, E>) this;
        return self;
    }

    @Override
    public <R> Result<R, E> flatMapLazy(Supplier<Function<? super V, ? extends Result<R, E>>> mapperSupplier) {
        // No unwrap(), no isOk() — just return this
        @SuppressWarnings("unchecked")
        Result<R, E> self = (Result<R, E>) this;
        return self;
    }
}
