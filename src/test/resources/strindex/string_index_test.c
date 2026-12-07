/*
 * C-level tests of the UTF-16 offset index (RuntimeStringIndexNativeTest).
 * Linked with siyo_rt.c, which runs siyo_program() on its program thread, as
 * for a compiled Siyo program. Run without SIYO_GC_STRESS: the exact
 * index_scan_units counts below assume no collection in between, except the
 * explicit ones.
 *
 * Every substring the runtime returns is compared with a reference computed
 * here from the string's UTF-16 units (Java's String.substring: the units in
 * [begin, end), a pair re-joined only when both of its halves are inside).
 *
 * Prints "ok <name>" or "FAIL <name>" per check, then "done <failures>";
 * exits 1 when anything failed.
 */
#define _GNU_SOURCE
#include "siyo_rt.h"

#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define MASK ((uintptr_t)0x5A5A5A5A5A5A5A5Aull)
#define K 64
#define MAX_UNITS 4096

static int failures;

static void check(int ok, const char *name) {
    printf("%s %s\n", ok ? "ok" : "FAIL", name);
    fflush(stdout);
    if (!ok) failures++;
}

static void check_count(uint64_t got, uint64_t want, const char *name) {
    if (got != want) printf("  %s: index_scan_units %llu, expected %llu\n", name, (unsigned long long)got,
            (unsigned long long)want);
    check(got == want, name);
}

/* --- reference --------------------------------------------------------------- */

static int is_high(uint16_t u) { return u >= 0xD800 && u <= 0xDBFF; }
static int is_low(uint16_t u) { return u >= 0xDC00 && u <= 0xDFFF; }

/* WTF-8 of n units, a pair as one 4-byte sequence; returns the byte count. */
static size_t encode(const uint16_t *units, size_t n, unsigned char *out) {
    size_t k = 0;
    for (size_t i = 0; i < n; i++) {
        uint32_t cp = units[i];
        if (is_high(units[i]) && i + 1 < n && is_low(units[i + 1])) {
            cp = 0x10000u + ((cp - 0xD800u) << 10) + (units[i + 1] - 0xDC00u);
            i++;
        }
        if (cp < 0x80) {
            out[k++] = (unsigned char)cp;
        } else if (cp < 0x800) {
            out[k++] = (unsigned char)(0xC0 | (cp >> 6));
            out[k++] = (unsigned char)(0x80 | (cp & 0x3F));
        } else if (cp < 0x10000) {
            out[k++] = (unsigned char)(0xE0 | (cp >> 12));
            out[k++] = (unsigned char)(0x80 | ((cp >> 6) & 0x3F));
            out[k++] = (unsigned char)(0x80 | (cp & 0x3F));
        } else {
            out[k++] = (unsigned char)(0xF0 | (cp >> 18));
            out[k++] = (unsigned char)(0x80 | ((cp >> 12) & 0x3F));
            out[k++] = (unsigned char)(0x80 | ((cp >> 6) & 0x3F));
            out[k++] = (unsigned char)(0x80 | (cp & 0x3F));
        }
    }
    return k;
}

static const SiyoStr empty = { SIYO_TAG_STR, 0, 0, "", NULL };

/* A new heap string of the n units (its own buffer). */
static SiyoStr *heap_str(const uint16_t *units, size_t n) {
    static unsigned char bytes[4 * MAX_UNITS];
    size_t len = encode(units, n, bytes);
    SiyoStr lit = { SIYO_TAG_STR, (int32_t)n, (int64_t)len, (const char *)bytes, NULL };
    return siyo_rt_str_concat(&lit, &empty);
}

/* Whether r is exactly units[begin, end). */
static int same_as(const SiyoStr *r, const uint16_t *units, size_t begin, size_t end) {
    static unsigned char bytes[4 * MAX_UNITS];
    size_t len = encode(units + begin, end - begin, bytes);
    return r != NULL && r->utf16_len == (int32_t)(end - begin) && r->len == (int64_t)len
            && memcmp(r->data, bytes, len) == 0;
}

/* Whether substring(s, b, e) and s[b] (when b < n) agree with the reference for s's n units. */
static int agrees(const SiyoStr *s, const uint16_t *units, size_t n, size_t b, size_t e) {
    SiyoStr *r = siyo_rt_str_substring(s, (int32_t)b, (int32_t)e);
    if (siyo_rt_pending_flag || !same_as(r, units, b, e)) return 0;
    if (b < n) {
        SiyoStr *c = siyo_rt_str_char_at(s, (int32_t)b);
        if (siyo_rt_pending_flag || !same_as(c, units, b, b + 1)) return 0;
    }
    return 1;
}

/* Every begin with end begin..begin+3 and the length, forwards then backwards. */
static int agrees_everywhere(const SiyoStr *s, const uint16_t *units, size_t n) {
    for (size_t b = 0; b <= n; b++) {
        for (size_t e = b; e <= b + 3 && e <= n; e++) {
            if (!agrees(s, units, n, b, e)) {
                printf("  disagrees at [%zu, %zu)\n", b, e);
                return 0;
            }
        }
        if (!agrees(s, units, n, b, n)) return 0;
    }
    for (size_t b = n; b-- > 0;) {
        if (!agrees(s, units, n, b, b + 1)) return 0;
        if (b + 70 <= n && !agrees(s, units, n, b, b + 70)) return 0;
    }
    return 1;
}

/* Whether substring(s, b, e) raises (and clears the exception). */
static int raises(const SiyoStr *s, int32_t b, int32_t e) {
    (void)siyo_rt_str_substring(s, b, e);
    if (!siyo_rt_pending_flag) return 0;
    (void)siyo_rt_catch();
    return 1;
}

static int raises_at(const SiyoStr *s, int32_t i) {
    (void)siyo_rt_str_char_at(s, i);
    if (!siyo_rt_pending_flag) return 0;
    (void)siyo_rt_catch();
    return 1;
}

static size_t fill(uint16_t *units, size_t at, uint16_t unit, size_t count) {
    for (size_t i = 0; i < count; i++) units[at + i] = unit;
    return at + count;
}

#define E_ACUTE 0x00E9
#define CJK 0x8A9E
#define HIGH 0xD83D
#define LOW 0xDE00

/* --- exact counts -------------------------------------------------------------- */

/* 63 é, a pair at units 63-64 (so the checkpoint at 64 is its low half), 70 é: 135 units. */
static size_t straddling(uint16_t *units) {
    size_t n = fill(units, 0, E_ACUTE, 63);
    units[n++] = HIGH;
    units[n++] = LOW;
    return fill(units, n, E_ACUTE, 70);
}

static void exact_counts(void) {
    uint16_t units[MAX_UNITS];
    size_t n = straddling(units);
    SiyoStr *s = heap_str(units, n);
    check(siyo_rt_index_checkpoints(s) == 0, "count: a new string has no checkpoints");

    /* Below K no checkpoint is needed: walks from unit 0, as without the index. */
    uint64_t before = siyo_rt_index_scan_count();
    check(agrees(s, units, n, 10, 12), "count: substring(s, 10, 12)");
    check_count(siyo_rt_index_scan_count() - before, 10 + 12 + 10 + 11, "count: below K walks from 0");
    check(siyo_rt_index_checkpoints(s) == 0, "count: below K makes no checkpoint");

    /* begin 64: checkpoint 64 is made by walking units 0..62 (63) and stops at the pair, whose
       low half unit 64 is; from it, 64 is reached walking 0 units; end 65 walks the pair (2). */
    before = siyo_rt_index_scan_count();
    SiyoStr *r = siyo_rt_str_substring(s, 64, 65);
    check(same_as(r, units, 64, 65), "count: substring(s, 64, 65) is the low half");
    check_count(siyo_rt_index_scan_count() - before, 63 + 0 + 2, "count: first checkpoint");
    check(siyo_rt_index_checkpoints(s) == 2, "count: checkpoints 0 and 64");

    /* 130: checkpoint 128 is extended from 64 (the pair from unit 63, 2, then 63 é); 128 -> 130
       is 2 and 128 -> 131 is 3. */
    before = siyo_rt_index_scan_count();
    r = siyo_rt_str_substring(s, 130, 131);
    check(same_as(r, units, 130, 131), "count: substring(s, 130, 131)");
    check_count(siyo_rt_index_scan_count() - before, 65 + 2 + 3, "count: extending a checkpoint");
    check(siyo_rt_index_checkpoints(s) == 3, "count: checkpoints 0, 64 and 128");

    /* Known checkpoints are not walked again: 64 and 128 are both checkpoints. */
    before = siyo_rt_index_scan_count();
    r = siyo_rt_str_substring(s, 64, 128);
    check(same_as(r, units, 64, 128), "count: substring(s, 64, 128)");
    check_count(siyo_rt_index_scan_count() - before, 0, "count: at checkpoints");
    before = siyo_rt_index_scan_count();
    r = siyo_rt_str_char_at(s, 100);
    check(same_as(r, units, 100, 101), "count: s[100]");
    check_count(siyo_rt_index_scan_count() - before, (100 - 63) + (101 - 63), "count: s[100] from checkpoint 64");
    before = siyo_rt_index_scan_count();
    r = siyo_rt_str_substring(s, 135, 135);
    check(same_as(r, units, 135, 135), "count: begin == end == length");
    check_count(siyo_rt_index_scan_count() - before, 0, "count: begin == end walks nothing");
    before = siyo_rt_index_scan_count();
    r = siyo_rt_str_substring(s, 129, 135);
    check(same_as(r, units, 129, 135), "count: end == length");
    check_count(siyo_rt_index_scan_count() - before, 1 + 7, "count: end == length from checkpoint 128");

    /* A collection clears the index; the string itself (a local) survives and is indexed again. */
    siyo_rt_gc_collect();
    check(siyo_rt_index_checkpoints(s) == 0, "count: a collection clears the index");
    before = siyo_rt_index_scan_count();
    r = siyo_rt_str_substring(s, 130, 131);
    check(same_as(r, units, 130, 131), "count: substring(s, 130, 131) after a collection");
    check_count(siyo_rt_index_scan_count() - before, 63 + 65 + 2 + 3, "count: rebuilt after a collection");

    /* A string under K units, and an ASCII one of any length, never get checkpoints. */
    uint16_t small[63];
    fill(small, 0, CJK, 63);
    SiyoStr *t = heap_str(small, 63);
    before = siyo_rt_index_scan_count();
    check(agrees(t, small, 63, 62, 63), "count: short string");
    check_count(siyo_rt_index_scan_count() - before, 62 + 63 + 62 + 63, "count: short string walks from 0");
    check(siyo_rt_index_checkpoints(t) == 0, "count: short string has no checkpoints");
    uint16_t ascii[300];
    fill(ascii, 0, 'a', 300);
    SiyoStr *a = heap_str(ascii, 300);
    before = siyo_rt_index_scan_count();
    check(agrees(a, ascii, 300, 250, 299), "count: ASCII string");
    check_count(siyo_rt_index_scan_count() - before, 0, "count: ASCII walks nothing");
    check(siyo_rt_index_checkpoints(a) == 0, "count: ASCII has no checkpoints");

    /* Units per operation stay bounded on a long string read at every index. */
    uint16_t many[MAX_UNITS];
    size_t m = 0;
    while (m + 3 <= 3000) {
        many[m++] = E_ACUTE;
        many[m++] = HIGH;
        many[m++] = LOW;
    }
    SiyoStr *big = heap_str(many, m);
    before = siyo_rt_index_scan_count();
    for (size_t i = 0; i < m; i++) (void)siyo_rt_str_char_at(big, (int32_t)i);
    uint64_t walked = siyo_rt_index_scan_count() - before;
    printf("  %zu reads, %llu units\n", m, (unsigned long long)walked);
    check(walked <= (uint64_t)m * (2 * K + 3), "count: a full read is linear");
}

/* --- edges ------------------------------------------------------------------- */

static void edges(void) {
    uint16_t units[MAX_UNITS];
    size_t n;

    n = straddling(units);
    check(agrees_everywhere(heap_str(units, n), units, n), "edge: pair across checkpoint 64");

    /* Pairs across every checkpoint up to 1024: pairs from unit 1 on (each checkpoint 2k+... odd). */
    n = 0;
    units[n++] = 'x';
    while (n + 2 <= 1030) {
        units[n++] = HIGH;
        units[n++] = LOW;
    }
    check(agrees_everywhere(heap_str(units, n), units, n), "edge: every checkpoint inside a pair");

    /* A lone high surrogate at 64 (before an ASCII unit) and a lone low at 128 (after a CJK unit). */
    n = fill(units, 0, E_ACUTE, 64);
    units[n++] = HIGH;
    units[n++] = 'x';
    n = fill(units, n, CJK, 62);
    units[n++] = LOW;
    n = fill(units, n, E_ACUTE, 40);
    check(n == 169 && units[64] == HIGH && units[128] == LOW, "edge: lone surrogates placed");
    check(agrees_everywhere(heap_str(units, n), units, n), "edge: lone surrogates at checkpoints");

    /* A lone low at 63 and a lone high at 127 (just before checkpoints), then a pair at 191-192. */
    n = fill(units, 0, CJK, 63);
    units[n++] = LOW;
    n = fill(units, n, E_ACUTE, 63);
    units[n++] = HIGH;
    n = fill(units, n, 'q', 63);
    units[n++] = HIGH;
    units[n++] = LOW;
    n = fill(units, n, E_ACUTE, 10);
    check(units[63] == LOW && units[127] == HIGH && units[191] == HIGH, "edge: lone surrogates before checkpoints");
    check(agrees_everywhere(heap_str(units, n), units, n), "edge: lone surrogates before checkpoints agree");

    /* Embedded NULs, at checkpoints and around them. */
    n = fill(units, 0, E_ACUTE, 300);
    units[0] = 0;
    units[63] = 0;
    units[64] = 0;
    units[128] = 0;
    units[299] = 0;
    SiyoStr *nul = heap_str(units, n);
    check(agrees_everywhere(nul, units, n), "edge: embedded NULs");

    /* Out of range, at and around the length (the messages are checked against the JVM in the corpus). */
    check(raises(nul, 0, 301) && raises(nul, 301, 301) && raises(nul, -1, 5) && raises(nul, 200, 199)
                    && raises(nul, 300, 299),
            "edge: substring out of range raises");
    check(raises_at(nul, 300) && raises_at(nul, -1) && raises_at(nul, 1 << 30), "edge: s[i] out of range raises");
    check(agrees(nul, units, n, 300, 300) && agrees(nul, units, n, 0, 300), "edge: end == length");
}

/* --- aliases ----------------------------------------------------------------- */

static void aliases(void) {
    uint16_t units[MAX_UNITS];
    size_t n = fill(units, 0, E_ACUTE, 40);
    while (n + 3 <= 600) {
        units[n++] = CJK;
        units[n++] = HIGH;
        units[n++] = LOW;
    }
    SiyoStr *p = heap_str(units, n);
    check(agrees(p, units, n, 590, 595), "alias: parent indexed near its end");

    /* A substring sharing the parent's bytes, indexed through its own (different) unit numbers. */
    SiyoStr *t = siyo_rt_str_substring(p, 40, 400);
    check(t->data == p->data + 80 && t->buf == p->buf, "alias: substring shares its parent's bytes");
    check(agrees_everywhere(t, units + 40, 360), "alias: substring indexed");
    check(agrees_everywhere(p, units, n), "alias: parent still agrees");

    /* Two headers over the same bytes: concatenating "" in place. */
    SiyoStr *q = siyo_rt_str_concat(p, &empty);
    check(q != p && q->data == p->data && q->len == p->len, "alias: two headers over the same bytes");
    check(agrees_everywhere(q, units, n) && agrees_everywhere(p, units, n), "alias: both headers agree");
    (void)siyo_rt_str_substring(p, 590, 598);
    (void)siyo_rt_str_substring(q, 70, 71);
    check(siyo_rt_index_checkpoints(q) >= 2, "alias: the second header has checkpoints of its own");

    /* A string extended in place while an older header over the same buffer is indexed. */
    uint16_t more[MAX_UNITS];
    memcpy(more, units, n * sizeof(uint16_t));
    size_t m = fill(more, n, 0x00F1, 300);
    SiyoStr *grown_from = siyo_rt_str_concat(p, &empty);
    SiyoStr *tail = heap_str(more + n, m - n);
    SiyoStr *older = siyo_rt_str_concat(grown_from, &empty);
    check(agrees(older, units, n, 500, 598), "alias: older header indexed to its end");
    SiyoStr *grown = siyo_rt_str_concat(older, tail);
    check(grown->data == older->data, "alias: appended in place over the older header's buffer");
    check(agrees(older, units, n, 590, 598), "alias: older header after the append");
    check(agrees_everywhere(grown, more, m), "alias: extended string agrees");
    check(agrees_everywhere(older, units, n), "alias: older header still agrees");
    check(raises(older, 0, (int32_t)n + 1) && raises_at(older, (int32_t)n), "alias: older header keeps its length");
}

/* --- the collector ----------------------------------------------------------- */

/* Overwrites the stack below the caller's frame, where dead helper frames left addresses. */
__attribute__((noinline))
static void scrub(void) {
    volatile unsigned char junk[256 * 1024];
    for (size_t i = 0; i < sizeof junk; i++) junk[i] = 0;
}

/* variant v: v é, then (CJK, pair) to 400 units; pairs land at a different phase per v. */
static size_t variant(uint16_t *units, int v) {
    size_t n = fill(units, 0, E_ACUTE, (size_t)v);
    while (n + 3 <= 400) {
        units[n++] = CJK;
        units[n++] = HIGH;
        units[n++] = LOW;
    }
    return n;
}

/* Live strings made just before each garbage one: their headers share its page, which therefore
   never empties and goes back to the pool (from where it could be carved for another size), so the
   dead header's address can come back as a header. Static, so the collector scans them. */
static SiyoStr *volatile keepers[32];
static int keeper_count;

/* A string of variant v, indexed up to its end (fully checkpointed); its hidden header address. */
__attribute__((noinline))
static uintptr_t indexed_garbage(int v) {
    uint16_t units[MAX_UNITS];
    size_t n = variant(units, v);
    keepers[keeper_count++ % 32] = siyo_rt_str_concat(&empty, &empty);
    SiyoStr *s = heap_str(units, n);
    int ok = agrees(s, units, n, n - 3, n) && siyo_rt_index_checkpoints(s) == (int64_t)(n / K) + 1;
    check(ok, "gc: garbage string indexed to its end");
    return (uintptr_t)s ^ MASK;
}

/* Headers over one string of variant v until one lands at the hidden address (or tries run out);
   1 if one did and it starts with no checkpoints and reads as its own content, not the dead
   string's. Every header is kept alive (in a scanned block), so allocation goes through all the
   free header blocks instead of recycling its own garbage. */
__attribute__((noinline))
static int reused_correctly(uintptr_t hidden, int v, int tries) {
    uint16_t units[MAX_UNITS];
    size_t n = variant(units, v);
    SiyoStr *x = heap_str(units, n);
    SiyoStr **live = siyo_rt_alloc((size_t)tries * sizeof(SiyoStr *));
    for (int i = 0; i < tries; i++) {
        SiyoStr *s = siyo_rt_str_concat(x, &empty);
        live[i] = s;
        if (((uintptr_t)s ^ MASK) != hidden) continue;
        if (siyo_rt_index_checkpoints(s) != 0) return 0;
        for (size_t b = 0; b + 3 <= n; b++) {
            if (!agrees(s, units, n, b, b + 3)) return 0;
        }
        return agrees(s, units, n, n - 3, n);
    }
    printf("  no header reused the address in %d tries\n", tries);
    return 0;
}

static void collector(void) {
    uintptr_t hidden = indexed_garbage(1);
    scrub();
    siyo_rt_gc_collect();
    /* The index does not keep its strings alive. */
    check(siyo_rt_gc_block_of((void *)(hidden ^ MASK)) == NULL, "gc: an indexed string is reclaimed");
    check(reused_correctly(hidden, 2, 200000), "gc: a new string at the reused address is indexed afresh");

    /* Many rounds: index, drop, collect, reuse. */
    int all = 1;
    for (int round = 0; round < 20; round++) {
        uintptr_t h = indexed_garbage(round % 3);
        scrub();
        siyo_rt_gc_collect();
        all &= siyo_rt_gc_block_of((void *)(h ^ MASK)) == NULL;
        all &= reused_correctly(h, (round % 3) + 1, 200000);
    }
    check(all, "gc: twenty rounds of reuse");
}

void siyo_program(void) {
    exact_counts();
    edges();
    aliases();
    collector();
    printf("done %d\n", failures);
    fflush(stdout);
    if (failures != 0) exit(1);
}
