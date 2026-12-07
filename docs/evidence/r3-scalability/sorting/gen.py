#!/usr/bin/env python3
"""Generates a ledger input with K distinct accounts and K/2 distinct categories (R3 Task 3).

    python3 -I gen.py K output.csv

Deterministic (fixed seed, standard library only). Account and category names mix ASCII, Turkish,
CJK, fullwidth (U+FF00 block) and emoji (supplementary, surrogate pairs) prefixes with a pseudo-random
suffix, so the UTF-16 order differs from code-point order and the names arrive in no sorted order. Every
account gets one row (every tenth a second one); category i first gets row i, the remaining rows pick
categories at random. Amounts come from a small set, so many categories tie on net and are ordered by
name. About one row in a hundred is invalid (rejected), so the ledger exits 3.
"""
import random
import sys

SEED = 20261207
PREFIXES = ["acct", "Şirket", "İş", "ağaç", "Ünal", "銀行", "東京", "Ａ", "ｶﾌｪ", "😀", "💳", "🏦",
            "zebra", "Acme, Inc.", "Main \"Gold\"", "priv", "Ωmega"]
ALPHABET = "abcdefghijklmnopqrstuvwxyzçğıöşüÇĞİÖŞÜ0123456789語字😀🎉"
AMOUNTS = ["-5.00", "-1.00", "1.00", "5.00", "10.00", "-10.00", "2.50", "-2.50"]


def quote(text):
    if "," in text or "\"" in text:
        return "\"" + text.replace("\"", "\"\"") + "\""
    return text


def names(rng, count, kind):
    seen = set()
    out = []
    while len(out) < count:
        suffix = "".join(rng.choice(ALPHABET) for _ in range(rng.randint(3, 8)))
        name = rng.choice(PREFIXES) + " " + kind + " " + suffix
        if name not in seen:
            seen.add(name)
            out.append(name)
    return out


def main():
    k = int(sys.argv[1])
    rng = random.Random(SEED + k)
    accounts = names(rng, k, "a")
    categories = names(rng, max(1, k // 2), "c")
    rows = []
    for i, account in enumerate(accounts):
        for _ in range(2 if i % 10 == 0 else 1):
            rows.append(account)
    rng.shuffle(rows)
    lines = ["date,account,category,amount,memo"]
    for i, account in enumerate(rows):
        category = categories[i] if i < len(categories) else rng.choice(categories)
        date = "2026-%02d-%02d" % (rng.randint(1, 12), rng.randint(1, 28))
        amount = rng.choice(AMOUNTS)
        if i % 100 == 99:
            amount = "1.5"  # invalid amount: rejected
        lines.append(",".join([date, quote(account), quote(category), amount, "memo %d" % i]))
    with open(sys.argv[2], "w", encoding="utf-8", newline="") as f:
        f.write("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
