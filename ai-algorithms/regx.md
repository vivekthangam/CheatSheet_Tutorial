[🏠 Back to Home](README.md)

# 📚 The Definitive RegEx Engineering Guide: Core to Advanced

This document provides a comprehensive architectural breakdown of Regular Expression (RegEx) mechanics. It is designed for developers building high-performance parsers, compilers, or validation engines.

---

## 📑 Table of Contents

### Track 1: Junior & Entry-Level Foundations

- [🌱 1. The Real-World Mental Model (Cookie Cutter & Maze)](#1-the-real-world-mental-model-the-cookie-cutter-stencil--the-searchlight)
- [🧩 2. The 5 Core Building Blocks of Regular Expressions](#2-the-5-core-building-blocks-of-regular-expressions)
- [💻 3. Beginner Code Walkthrough: High-Performance Java Validation](#3-beginner-code-walkthrough-high-performance-java-validation)
- [💥 4. What Happens When Things Break? (Top 3 Disasters)](#4-what-happens-when-things-break-top-3-disasters)
- [⚠️ 5. Top 5 Beginner Mistakes in Production](#5-top-5-beginner-mistakes-in-production)
- [🎯 6. Top 10 Junior Interview Questions (With "ELI5" Answers)](#6-top-10-junior-interview-questions-with-explain-like-im-5-answers)

### Track 2: Advanced Mechanics & Pattern Catalog

1. [🧠 1. Engine Fundamentals & Character Logic (DFA vs NFA)](#1-engine-fundamentals--character-logic-dfa-vs-nfa)
2. [⚡ 2. Quantifiers & The Backtracking Mechanism](#2-quantifiers--the-backtracking-mechanism)
3. [🎯 3. Advanced Grouping & Memory Management](#3-advanced-grouping--memory-management)
4. [🛡️ 4. ReDoS Security & Engine Performance Optimization](#4-engine-performance--redos-security-vulnerabilities)
5. [📋 5. 110+ Production-Ready Regex Patterns Catalog](#5-the-comprehensive-110-pattern-catalog)
6. [🎓 6. Senior RegEx & Parsing Interview Preparation Q&A](#-senior-regex--parsing-interview-preparation--scenario-qa)
7. [🔄 7. Architectural Transferability: Where & How to Apply Elsewhere](#-architectural-transferability-where--how-to-apply-elsewhere)

---

# TRACK 1: THE JUNIOR & ENTRY-LEVEL FOUNDATIONS (ZERO-TO-HERO)

## 1. The Real-World Mental Model (The Cookie Cutter Stencil & The Searchlight)

### What Is a Regular Expression Really?
Imagine you are a detective searching through a 500-page telephone directory:
- **Without RegEx (Manual Code):** You write 50 nested `if-else` loops checking: *"Is character 0 a digit? Is character 1 a digit? Is character 3 a hyphen? Is character 4 an @ sign?"* Your code becomes 200 lines of brittle, unmaintainable spaghetti.
- **With RegEx (The Cookie-Cutter Stencil):** You cut a geometric stencil out of cardboard:
  - `\d{3}-\d{3}-\d{4}` (3 digits, hyphen, 3 digits, hyphen, 4 digits).
  - You slide this cardboard cutout over the newspaper pages. Wherever text fits perfectly through the holes, **it instantly lights up as a match!**
- **The Engine Warning (The Maze Explorer):**
  - Most regex engines (Java, Python, JavaScript, PCRE) use an **NFA (Nondeterministic Finite Automaton)**.
  - Think of the engine like a mouse exploring a maze. When it sees `(a+)+$`, it tries path 1. If it fails at the end, it **backtracks** and tries path 2, then path 3...
  - If a hacker sends a string like `aaaaaaaaaaaaaaaaaaaaaaaaaaaa!`, the engine attempts $2^{30}$ ($1.07\text{ billion}$) backtracks, pinning your server CPU at 100%! This is called **Catastrophic Backtracking (ReDoS)**.

---

## 2. The 5 Core Building Blocks of Regular Expressions

| Token                                             | What It Means                                                 | Real-World Analogy                                                                      | Example Match                                           |
| :------------------------------------------------ | :------------------------------------------------------------ | :-------------------------------------------------------------------------------------- | :------------------------------------------------------ |
| **Character Classes** (`\d`, `\w`, `\s`, `[A-Z]`) | Matches any ONE character from a defined set.                 | A shape sorter box (only square pegs fit in `\d`).                                      | `\d` matches `7`, `\w` matches `k`, `\s` matches space. |
| **Quantifiers** (`*`, `+`, `?`, `{n,m}`)          | Specifies HOW MANY times the preceding token can repeat.      | Ordering scoops of ice cream (`*` = 0 or more, `+` = 1 or more, `?` = optional 0 or 1). | `\d{3}` matches `555`, `a+` matches `aaaa`.             |
| **Anchors** (`^`, `$`, `\b`)                      | Matches POSITIONS, not actual characters (Zero-width).        | The front and rear bumpers of a car (`^` = Start, `$` = End).                           | `^\d+$` ensures the ENTIRE string is digits.            |
| **Capturing Groups** (`(...)`)                    | Packages matched characters into memory slots for extraction. | Placing selected items into labeled shopping bags (Group 1, Group 2).                   | `(\w+)@(\w+\.com)` extracts username and domain.        |
| **Lookarounds** (`(?=...)`, `(?!...)`)            | Checks ahead or behind without consuming characters.          | Looking through a keyhole to see if a light is on before opening the door.              | `\d+(?=px)` matches `100` only if followed by `px`.     |

---

## 3. Beginner Code Walkthrough: High-Performance Java Validation

```java`
package com.example.regex.basics;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RegexMasterclass {

    // 🌟 Trainer Rule #1: ALWAYS compile Patterns as static final constants!
    // Pattern.compile() compiles the regex into internal byte-code automata.
    // Compiling inside a method or loop wastes millions of CPU cycles!
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
        "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,6}$"
    );

    private static final Pattern ORDER_EXTRACTOR = Pattern.compile(
        "Order #(?<orderId>\\d+):\\s+\\$(?<amount>\\d+\\.\\d{2})"
    );

    public static void main(String[] args) {
        // =====================================================================
        // 1. Validating Strings (Email Verification)
        // =====================================================================
        String inputEmail = "alice.smith@example.com";
        boolean isValid = EMAIL_PATTERN.matcher(inputEmail).matches();
        System.out.println("Is email valid? " + isValid); // true

        // =====================================================================
        // 2. Extracting Named Capturing Groups
        // =====================================================================
        String logLine = "2026-09-04 INFO Order #99182: $149.95 processed successfully";
        Matcher matcher = ORDER_EXTRACTOR.matcher(logLine);

        if (matcher.find()) {
            // Extract using named groups for readable, self-documenting code!
            String orderId = matcher.group("orderId"); // "99182"
            String amount = matcher.group("amount");   // "149.95"
            System.out.printf("✅ Extracted: Order ID = %s, Total = $%s%n", orderId, amount);
        }
    }
}
```

---

## 4. What Happens When Things Break? (Top 3 Disasters)

1. **The Catastrophic Backtracking CPU Freeze (ReDoS):**
   A developer writes `^([a-zA-Z0-9]+)+$` for email validation. An attacker submits `aaaaaaaaaaaaaaaaaaaaaaaaaaaa!`. Because the nested quantifiers have multiple overlapping matching paths, the engine tests $2^{28}$ combinations. The thread locks at 100% CPU for **45 minutes**, taking down production! **Fix:** Never nest quantifiers `(a+)+` and use possessive quantifiers `++` or atomic groups.
2. **The Forgotten Anchors Security Bypass:**
   Validating a credit card number with `\d{16}` instead of `^\d{16}$`. An attacker injects `admin' OR 1=1; 1234567812345678`. Because `\d{16}` searches for *any substring*, `matcher.find()` returns `true`, completely bypassing input validation! **Fix:** Always anchor with `^` and `$`.
3. **The Un-escaped Dot Vulnerability:**
   Writing `192.168.1.1` to validate an IP address. In regex, `.` is a wildcard matching ANY character! It happily matches `192A168B1C1`. **Fix:** Escape literal dots with `\.`.

---

## 5. Top 5 Beginner Mistakes in Production

1. **Using `String.matches()` Inside Loops:** `str.matches(regex)` secretly recompiles a brand new `Pattern` object on every single invocation! In a loop of 100,000 items, you recompile the pattern 100,000 times. Pre-compile with `private static final Pattern`.
2. **Using RegEx to Parse Full HTML or JSON:** Trying to scrape complex nested HTML with regular expressions. HTML is not a regular language (it has arbitrary nesting); regex cannot balance arbitrary tags safely. Use a dedicated parser like `Jsoup` or `Jackson`.
3. **Excessive Capturing Groups:** Writing `(\d{4})-(\d{2})-(\d{2})` when you only care about matching, not extracting. Every `(...)` allocates a memory capture slot. Use non-capturing groups `(?:...)` to reduce memory overhead.
4. **Confusing `matcher.matches()` with `matcher.find()`:** `matches()` requires the ENTIRE string to fit the pattern. `find()` searches for a matching substring anywhere inside the string.
5. **Forgetting Multiline Mode Flags:** By default, `^` and `$` only match the beginning and end of the entire string, not individual lines. To match line-by-line in a multi-line document, pass `Pattern.MULTILINE` (`(?m)`).

---

## 6. Top 10 Junior Interview Questions (With "Explain Like I'm 5" Answers)

### Q1: What is a Regular Expression and when should you avoid using it?

- **ELI5 Answer:** *"A geometric stencil for spotting patterns in text. Avoid it when you are trying to parse complex nested trees like HTML or JSON—use a real parser like Jsoup instead of forcing a stencil to bend around corners!"*
- **Technical Answer:** *"A regular expression is a sequence of characters defining a search pattern based on formal language theory. It should be avoided for deeply nested, recursive structures (like HTML, XML, or JSON), for performance-critical high-frequency tokenizers where simple `indexOf`/`startsWith` suffices, and when patterns become unreadable."*

### Q2: What is the difference between `Pattern.compile()` and `String.matches()`?

- **ELI5 Answer:** *"`Pattern.compile()` builds a metal stamp once and re-uses it 10,000 times. `String.matches()` carves a brand new wooden stamp every single time you stamp an envelope, throwing it in the trash immediately after."*
- **Technical Answer:** *"`Pattern.compile()` translates the regex string into an internal state machine (automaton) once. `String.matches(regex)` internally invokes `Pattern.compile(regex).matcher(this).matches()` on every call, causing massive CPU allocation overhead inside loops. Production code must use pre-compiled `static final Pattern` instances."*

### Q3: What is the difference between Greedy, Reluctant (Lazy), and Possessive quantifiers?

- **ELI5 Answer:** *"`Greedy` eats the whole buffet and only gives food back if it chokes (`.*`). `Lazy` takes the smallest bite possible and only eats more if forced (`.*?`). `Possessive` eats everything in sight and will NEVER give a single bite back even if it dies (`.*+`)."*
- **Technical Answer:** *"`Greedy` (`.*`): Matches as many characters as possible, backtracking if downstream tokens fail. `Reluctant/Lazy` (`.*?`): Matches as few characters as possible, expanding only when needed. `Possessive` (`.*+`): Matches as many characters as possible and **forbids backtracking**, completely eliminating ReDoS vulnerabilities."*

### Q4: What is ReDoS (Regular Expression Denial of Service)?

- **ELI5 Answer:** *"Giving a robot a math problem that has $2^{30}$ possible rabbit holes to check. The robot's computer brain overheats and freezes while the whole factory stops running."*
- **Technical Answer:** *"ReDoS occurs when an engine (NFA) evaluates a pattern with nested, overlapping quantifiers (e.g., `(a+)+$`) against non-matching input. The engine performs exponential backtracking ($O(2^n)$), consuming 100% CPU for seconds or minutes and starving application worker threads."*

### Q5: What is the difference between `\d` and `[0-9]`?

- **ELI5 Answer:** *"`[0-9]` only matches standard English numbers 0 through 9. In some languages and Unicode configurations, `\d` can also match Arabic, Hindi, or Thai numeric symbols!"*
- **Technical Answer:** *"In ASCII mode, `\d` is identical to `[0-9]`. However, in full Unicode mode (`Pattern.UNICODE_CHARACTER_CLASS`), `\d` matches any Unicode character with the numeric digit property, including full-width numbers and non-Latin digits."*

### Q6: What do `^` and `$` do, and why are they critical in security?

- **ELI5 Answer:** *"The front door and back door of a house. Without them, an intruder can sneak inside while hiding in the middle of a crowd."*
- **Technical Answer:** *"`^` asserts the start of the input string, and `$` asserts the end. In security validations (e.g. usernames, account numbers), omitting anchors allows malicious SQL injection or script payloads to pass validation as long as a valid substring exists within the payload."*

### Q7: What is the difference between Capturing Group `(...)` and Non-Capturing Group `(?:...)`?

- **ELI5 Answer:** *"`(...)` puts the treasure into a numbered backpack to take home. `(?:...)` just groups the items together to apply a rule without wasting backpack space."*
| - **Technical Answer:** *"`(...)` captures the matched text into numbered memory slots (`group(1)`, `group(2)`), incurring object allocation overhead. `(?:...)` groups tokens for quantifier or alternation logic (e.g., `(?:https` | http)://`) without allocating capture memory, improving speed."*` |
| ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ----------------------------------------------------------------- |

### Q8: What is a Word Boundary `\b`?

- **ELI5 Answer:** *"The space between words: checking if a word stands completely on its own, like looking for the word 'cat' without accidentally matching 'caterpillar' or 'bobcat'."*
- **Technical Answer:** *"`\b` is a zero-width assertion that matches at any position where one side is a word character (`\w`) and the other side is a non-word character (`\W` or line edge). `\bcat\b` matches 'cat', but not 'scatter' or 'catch'."*

### Q9: How does a Positive Lookahead `(?=...)` work?

- **ELI5 Answer:** *"Standing at a door and peeking through the peephole to make sure a friend is standing there, but without actually unlocking or opening the door."*
- **Technical Answer:** *"`(?=...)` is a zero-width positive lookahead assertion. It verifies that the text immediately following the current position matches the sub-pattern, but does **not consume characters** or move the matching pointer forward. Used heavily in password strength validation (e.g., must contain at least one digit: `(?=.*\d)`)."*

### Q10: How do you match a literal dot `.` or plus sign `+`?

- **ELI5 Answer:** *"Putting a shield (`\`) in front of the magic wand so it acts like a normal piece of wood instead of casting a spell."*`
- **Technical Answer:** *"Because `.` and `+` are metacharacters in regex, you must escape them with a backslash (`\.`, `\+`). In Java strings, because the backslash itself is an escape character, you must write double backslashes: `\"\\.\"` or `Pattern.quote(\".\")`."*

---

## 1. Engine Fundamentals & Character Logic (DFA vs NFA)

RegEx engines function as a **Finite State Automaton**. The engine moves a pointer through the input string based on the instructions provided in your pattern.

### 1.1 Metacharacters and Escaping
Metacharacters are symbols that carry functional logic. If you need to match the literal character, you must use the escape character `\`.`
* **The Wildcard (`.`):** Matches any single character except line breaks.
* **Escaping:** To find a literal plus sign in a mathematical expression, use `\+`.
* **Example:** `\.com` matches the string ".com" but ignores "acom" or "bcom".

### 1.2 Character Classes `[]`
A character class allows you to define a set of characters, any **one** of which can trigger a match at that position.
* **Ranges:** `[a-z]` (any lowercase letter), `[0-9]` (any digit).
* **Negation `^`:**When placed as the first character inside brackets, it matches anything**not** in that set. `[^0-9]` matches all non-digits.
* **Performance Note:** Explicit character classes like `[a-zA-Z]` are faster for engines than the wildcard `.` because they provide a narrower search scope for the pointer.

### 1.3 Shorthand Reference Table
| Symbol | Equivalent     | Technical Explanation                                                         |
| :----- | :------------- | :---------------------------------------------------------------------------- |
| `\d`   | `[0-9]`        | Matches any numeric digit.                                                    |
| `\w`   | `[a-zA-Z0-9_]` | Matches "Word" characters (letters, numbers, and underscores).                |
| `\s`   | `[ \t\r\n\f]`  | Matches whitespace (spaces, tabs, carriage returns, line feeds).              |
| `\b`   | `Position`     | **Word Boundary**: Matches the zero-width position between a `\w` and a `\W`. |

---

## 2. Quantifiers & The Backtracking Mechanism

Quantifiers determine how many times a character or group must repeat for a match to occur.

### 2.1 Standard Repetition
* `*` (Star): Match 0 or more times.
* `+` (Plus): Match 1 or more times.
* `?` (Question): Match 0 or 1 time (makes the preceding token optional).
* `{n}`: Exactly `n` times.
* `{n,m}`: Match at least `n` times but no more than `m` times.


### 2.2 Greedy vs. Lazy (Non-Greedy) Matching
By default, quantifiers are **Greedy**; they consume as much of the string as possible. Adding a `?` after a quantifier makes it **Lazy**, meaning it stops at the earliest possible match.

* **Target String:** `[Data A] some text [Data B]`
* **Greedy Pattern:** `\[.*\]`
    * **Logic:** The engine finds the first `[` and scans to the *very last* `]` in the string.
    * **Result:** `[Data A] some text [Data B]`
* **Lazy Pattern:** `\[.*?\]`
    * **Logic:** The engine finds the first `[` and stops at the *very next* `]`.
    * **Result:** `[Data A]`

---

## 3. Advanced Grouping & Memory Management

Groups allow you to isolate segments of data and apply logic (like OR operators) to multiple tokens.

### 3.1 Capturing Groups `(...)`
Everything inside parentheses is captured into a numbered memory slot (Group 1, Group 2, etc.).
* **Pattern:** `(\d{3})-(\d{3})` applied to `888-555`
* **Result:** Group 1 = `888`, Group 2 = `555`.

### 3.2 Non-Capturing Groups `(?:...)`
Groups tokens for logic but does **not** store the result in memory.
* **Architecture:** Use these to optimize performance and reduce memory overhead during heavy parsing.
| * **Example:** `(?:https` | ftp)://\w+` groups the protocols for the OR check but only captures the full URL.` |
| ------------------------- | ---------------------------------------------------------------------------------- |

### 3.3 Backreferences `\1`
This allows a pattern to refer back to a capture group matched earlier in the same string.
* **Example:** `(['"])(.*?)\1`
* **Logic:** If Group 1 captures a single quote `'`, the `\1` at the end forces the engine to look for a matching single quote, preventing mismatched quotes like `'text"`.

---

## 4. Zero-Width Assertions (Lookarounds)

Lookarounds are "non-consuming." They check if a condition is met but do not move the engine's pointer forward in the string.

### 4.1 Lookaheads (Forward Looking)
* **Positive Lookahead `(?=...)`**: Match X only if followed by Y.
    * **Pattern:** `\w+(?=\.tsx)`
    * **Example:** In `Main.tsx`, it matches `Main` but only because `.tsx` follows it.
* **Negative Lookahead `(?!...)`**: Match X only if NOT followed by Y.
    * **Pattern:** `\b(?!internal_)\w+`
    * **Example:**Matches words that do**not** begin with the prefix "internal_".

### 4.2 Lookbehinds (Backward Looking)
* **Positive Lookbehind `(?<=...)`**: Match X only if preceded by Y.
    * **Pattern:** `(?<=\$)\d+`
    * **Example:** In `$500`, it matches `500` because the `$` precedes it.
* **Negative Lookbehind `(?<!...)`**: Match X only if NOT preceded by Y.
    * **Pattern:** `(?<!-)\d+`
    * **Example:** Matches digits that are not part of a negative number (not preceded by `-`).


---

## 5. Daily Use Advanced Case Library

### 5.1 Strong Password Validation
**Logic:** Requires at least one lowercase, one uppercase, one digit, one special character, and a minimum length of 8.
```regex`
^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{8,}$
```

### 5.2 SQL Query Parser (Tables & Columns)
**Logic:** Extracts column names and the target table from a SQL SELECT statement while ignoring case.

Code snippet
```regex`
(?i)SELECT\s+(.+?)\s+FROM\s+([a-zA-Z_]\w*)
```
Explanation: (?i) makes it case-insensitive. Group 1 is columns, Group 2 is the table name.

### 5.3 Environment Variable Parser
**Logic:** Parses .env files, handling single quotes, double quotes, and unquoted values.

Code snippet
```regex`
^\s*([A-Z_]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^#\n\s]+))
```
Explanation: Captures Key in Group 1, and Value in Groups 2, 3, or 4 based on quoting.

### 5.4 Semantic Versioning (SemVer)
**Logic:** Validates version strings like 1.2.3-beta+build.10.


Code snippet
```regex`
^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-((?:0|[1-9]\d*|\d*[a-zA-Z-][0-9a-zA-Z-]*)(?:\.(?:0|[1-9]\d*|\d*[a-zA-Z-][0-9a-zA-Z-]*))*))?(?:\+([0-9a-zA-Z-]+(?:\.[0-9a-zA-Z-]+)*))?$
```
### 5.5 IP Address (IPv4) Strict Validation
**Logic:** Ensures each of the four octets is a valid number between 0 and 255.

Code snippet
```regex`
^(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$
```

### 6. Performance & Optimization
**Avoid Catastrophic Backtracking:** Never nest quantifiers like (a+)+. This can crash your app by creating exponential search paths.

**Anchor Patterns:** Use ^ (start) and $ (end) whenever possible to prevent the engine from starting a search at every single character in a long string.

**Atomic Groups:** (?>...): (If supported by your language) These "lock in" a match and prevent the engine from re-scanning if the rest of the pattern fails, greatly increasing speed.

# 🏆 The RegEx 100+ Scenario Masterclass

This guide uses scenario-based learning to move from fundamental character matching to complex architectural parsing.

---

## 📂 Category 1: Basic Character Matching (Scenarios 1-15)
* Focus: Literals, Wildcards, and Escaping.*

1.  **Exact Match:** Find the word "error" in a log file.
    * `error`
2.  **Case Insensitivity:** Find "ERROR", "Error", or "error".
    * `(?i)error`
3.  **Literal Period:** Match a file extension `.js`.
    * `\.js` (The `\` stops the `.` from being a wildcard).`
4.  **Literal Plus:** Match a mathematical `+` in a string.
    * `\+`
5.  **Wildcard matching:** Match "cat", "cot", "c!t".
    * `c.t`
6.  **Matching a backslash:** Find a Windows path `C:\`.`
    * `C:\\`
7.  **Match Start of Line:** Ensure a log starts with "INFO".
    * `^INFO`
8.  **Match End of Line:** Ensure a line ends with a semicolon `;`.
    * `;$`
9.  **Whitespace:** Match any single space or tab.
    * `\s`
10. **Non-Whitespace:** Match any character that isn't a space.
    * `\S`
11. **Word Characters:** Match any letter or number (Alphanumeric).
    * `\w`
12. **Non-Word Characters:** Match symbols like `@`, `#`, `!`.
    * `\W`
13. **Digit Matching:** Find any single number.
    * `\d`
14. **Non-Digit:** Find any character that isn't a number.
    * `\D`
15. **The Null Match:** Match an empty line.
    * `^$`

---

## 📂 Category 2: Character Sets & Ranges (Scenarios 16-30)
* Focus: Defining boundaries and exclusions.*

1. **Specific Vowels:** Match any vowel.
    * `[aeiou]`
2. **Consonants (Negation):** Match anything that is NOT a vowel.
    * `[^aeiou]`
3. **Lowercase Range:** Match any letter from a to z.
    * `[a-z]`
4. **Uppercase Range:** Match any letter from A to Z.
    * `[A-Z]`
5. **Hexadecimal:** Match characters allowed in Hex codes.
    * `[a-fA-F0-9]`
6. **Specific Symbols:** Match only `@` or `.`.
    * `[@.]`
7. **Alphanumeric Start:** Ensure a string starts with a letter.
    * `^[a-zA-Z]`
8. **Ending with Number:** Ensure a string ends with a digit.
    * `\d$`
9. **No Special Chars:** Match a string with no symbols.
    * `^[a-zA-Z0-9]*$`
10. **ASCII Range:** Match any standard ASCII character.
    * `[\x00-\x7F]`
11. **File Naming:** Match characters valid for a filename.
| * `[^\\/:*?"<>` | ]`` |
| --------------- | --- |
1. **Capitalized Words:** Match a word starting with an uppercase letter.
    * `[A-Z][a-z]*`
2. **Vowel and Digit:** Match a string that has one vowel followed by one digit.
    * `[aeiou]\d`
3. **Disallowing Spaces:** Match a string that has no spaces.
    * `^[^\s]*$`
4. **Match specific brackets:** Find literal `[` or `]`.
    * `[\[\]]`

---

## 📂 Category 3: Quantifiers & Repetition (Scenarios 31-50)
* Focus: Controlling length and frequency.*


1. **Optional Character:** Match "color" or "colour".
    * `colou?r`
2. **One or More:** Match a string of digits (at least one).
    * `\d+`
3. **Zero or More:** Match a word that might have trailing spaces.
    * `word\s*`
4. **Fixed Length:** Match exactly a 5-digit zip code.
    * `^\d{5}$`
5. **Range Length:** Match a username between 3 and 16 characters.
    * `^[a-z0-9_-]{3,16}$`
6. **Minimum Length:** Match a password with at least 8 characters.
    * `.{8,}`
7. **Greedy Matching:** Match everything between `<div>` and `</div>`.
    * `<div>.*</div>`
8. **Lazy Matching:** Match the first `<div>` tags in a list.
    * `<div>.*?</div>`
9. **Optional Prefix:** Match a phone number that might start with `+1`.
    * `(\+1)?\d{10}`
10. **Exactly Two:** Match a double-letter like "aa".
    * `([a-z])\1`
11. **Limit Repetitions:** Match a word with max 3 vowels in a row.
    * `[aeiou]{1,3}`
12. **Repeating Groups:** Match `abcabcabc`.
    * `(abc){3}`
13. **Phone Number Format:** Match `123-456-7890`.
    * `\d{3}-\d{3}-\d{4}`
14. **Price Tag:** Match `$10`, `$10.99`, or `$10.5`.
    * `\$\d+(\.\d{1,2})?`
15. **IP Segment:** Match a number from 0-999 (3 digits max).
    * `\d{1,3}`
16. **Binary String:** Match a string of 0s and 1s.
    * `^[01]+$`
17. **Multiple Newlines:** Match two or more consecutive newlines.
    * `\n{2,}`
18. **C-Style Comments:** Match `/* ... */`.
    * `\/\*[\s\S]*?\*\/`
19. **HTML Tags:** Match any opening tag `<p>`, `<h1>`.
    * `<[a-z0-9]+>`
20. **Leading Zeros:** Find numbers that start with `0`.
    * `^0\d+`

---

## 📂 Category 4: Grouping & Capturing (Scenarios 51-70)
* Focus: Data extraction and backreferences.*

| --- | --- | --- |
| --- | --- | --- |
1. **Simple Extraction:** Extract the domain from `email@domain.com`.
    * `@([a-z0-9.-]+)`
2. **Non-Capturing:** Group protocols but don't save them.
| * `(?:http` | https | ftp)://`` |
| ----------- | ----- | --------- |
1. **Named Groups:** Extract `year`, `month`, `day` (Language dependent).
    * `(?P<year>\d{4})-(?P<month>\d{2})-(?P<day>\d{2})`
2. **Nested Groups:** Match and capture area code and local number separately.
    * `((\d{3})-(\d{3}-\d{4}))`
3. **OR Logic:** Match "Apple" OR "Orange".
| * `(Apple` | Orange)`` |
| ---------- | --------- |
1. **Backreference duplicate:** Find duplicate words `the the`.
    * `(\b\w+)\s+\1`
2. **Quote Matching:** Match text inside `'single'` or `"double"` quotes.
    * `(['"])(.*?)\1`
3. **Protocol + Domain:** Extract components of `https://google.com`.
    * `(\w+):\/\/([^/]+)`
4. **Swapping Words:** Use groups to swap "First Last" to "Last, First".
    * `(\w+)\s(\w+)` -> Replace with `$2, $1`
5. **Strip HTML:** Find all tags to remove them.
    * `<[^>]*>`
6. **CSV Parsing:** Match columns in a CSV line.
    * `([^,]+)`
7. **MAC Address:** Match `00:1A:2B:3C:4D:5E`.
    * `([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})`
8. **Markdown Bold:** Match `**text**`.
| * `(\*\*` | __)(.*?)\1`` | __  |
| --------- | ------------ | --- |
1. **Environment Variables:** Match `KEY=VALUE`.
    * `^(\w+)=(.*)$`
2. **SQL Values:** Match values in `INSERT INTO (...) VALUES ('val1', 'val2')`.
    * `'([^']*)'`
3. **Time Format:** Match `HH:MM:SS`.
    * `(\d{2}):(\d{2}):(\d{2})`
4. **Log Date:** Extract date from `[2025-01-01 10:00]`.
    * `\[(\d{4}-\d{2}-\d{2})`
5. **URL Path:** Extract the path from `site.com/path/to/page`.
    * `site\.com/(.*)`
6. **Currency Code:** Match `100 USD`, `50 EUR`.
    * `(\d+)\s([A-Z]{3})`
7. **Version Extraction:** Get major/minor from `v1.2.3`.
    * `v(\d+)\.(\d+)`

---

## 📂 Category 5: Assertions & Lookarounds (Scenarios 71-90)
* Focus: Zero-width conditions (The "Advanced" stuff).*


1. **Positive Lookahead:** Match a word only if followed by a semicolon.
    * `\w+(?=;)`
2. **Negative Lookahead:** Match a word only if NOT followed by "ing".
    * `\b\w+\b(?!ing)`
3. **Positive Lookbehind:** Match digits only if they follow a `$`.
    * `(?<=\$)\d+`
4. **Negative Lookbehind:** Match numbers only if NOT preceded by a minus `-`.
    * `(?<!-)\d+`
5. **Strong Password (Lookahead combo):** Must have 1 digit and 1 uppercase.
    * `^(?=.*\d)(?=.*[A-Z]).{8,}$`
6. **Extracting content between specific tags:**
    * `(?<=<title>).*?(?=</title>)`
7. **Matching whole words only:**
| * `(?<=\s` | ^)word(?=\s | $)`` |
| ---------- | ----------- | ---- |
1. **Filter by extension:** Match filenames that are NOT `.exe`.
    * `^.*(?!\.exe$).*$`
2. **Complex URL Validation:** Ensure it has `https` and ends in `.com`.
    * `^(?=https).*?\.com$`
3. **Lookaround for decimal:** Match numbers with exactly two decimals.
    * `\d+(?=\.\d{2}$)`
4. **Lookahead for space:** Match words followed by a space (without including the space).
    * `\w+(?=\s)`
5. **Lookbehind for "Ref:":** Match ID in `Ref:12345`.
    * `(?<=Ref:)\d+`
6. **Excluding specific word:** Match any word except "admin".
    * `\b(?!admin\b)\w+\b`
7. **Multiple Lookarounds:** Ensure string has length 8-10 AND contains a symbol.
    * `^(?=.*[!@#$%^&*])(?=.{8,10}$).*$`
8. **Check for no digits:** String must contain no digits.
    * `^(?!\d+$).*$`
9. **Lookahead for camelCase humps:**
    * `[a-z](?=[A-Z])`
10. **Conditional Protocol:** Match domain only if `http` is present.
    * `(?<=http://)[a-z.]+`
11. **Negative Lookahead for file extension:** Everything except `.log` and `.txt`.
| * `^.*\.(?!(log` | txt)$)[^.]+$`` |
| ---------------- | -------------- |
1. **Match variable name:** Not starting with a digit.
    * `^(?!\d)\w+$`
2. **Lookahead for price:** Find digits followed by "USD".
    * `\d+(?=\s?USD)`

| --- | --- | --- | --- | --- |
| --- | --- | --- | -   | -   |
---
| --- | --- |

| --- | --- |
## 📂 Category 6: Real World Architecture (Scenarios 91-100+)
* Focus: Complex strings and edge cases.*

| --- | --- | --- | --- | --- |
| --- | --- | --- |  -  |  -  |
| --- | --- |  -  |  -  |  -  |
| --- | --- |  -  |  -  |  -  |
| --- | --- |  -  |  -  |  -  |
1. **Full Email (RFC 5322):**
| * `[a-z0-9!#$%&'*+/=?^_`{ | }~-]+(?:\.[a-z0-9!#$%&'*+/=?^_`{` | }~-]+)*@(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\.)+[a-z0-9](?:[a-z0-9-]*[a-z0-9])?`` |
1. **IPv4 Validation (Strict 0-255):**
| * `^(?:(?:25[0-5]` | 2[0-4][0-9] | [01]?[0-9][0-9]?)\.){3}(?:25[0-5] | 2[0-4][0-9] | [01]?[0-9][0-9]?)$`` |
1. **Removing Comment Blocks from Source:**
| * `(\/\*[\s\S]*?\*\/` | \/\/.+)`` |
| --------------------- | --------- |
1. **JSON Key-Value Parser:**
    * `"([^"]+)":\s*"([^"]*)"`
2. **YouTube URL ID Extractor:**
| * `(?:v=` | \/)([0-9A-Za-z_-]{11}).*`` |
| --------- | -------------------------- |
1. **CSS Hex Colors (3 or 6 chars):**
| * `^#([A-Fa-f0-9]{6}` | [A-Fa-f0-9]{3})$`` |
| --------------------- | ------------------ |
1. **Extracting Attributes from HTML:**
    * `(\w+)\s*=\s*["']([^"']*)["']`
2. **Validating UUID/GUID:**
    * `^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$`
3. **Finding "TODO" in code:**
    * `(?i)\/\/.*TODO.*`
4. **CamelCase to Snake_Case Humps:**
    * `([a-z])([A-Z])` -> Replace with `$1_$2`
5. **Removing Leading/Trailing Whitespace:**
| * `^\s+` | \s+$`` |
| -------- | ------ |
1. **Extracting Markdown Links:**
    * `\[([^\]]+)\]\(([^)]+)\)`

---

## 🛠️ Performance Tip
* **Avoid Nested Quantifiers:** `(a+)+` can crash your app (Catastrophic Backtracking).
* **Be Specific:** `[^"]*` is much faster than `.*?` for matching quoted strings.

# 🏆 The RegEx 100+ Scenario Masterclass (Multi-Language Edition)

This guide provides a comprehensive scenario-based roadmap for mastering Regular Expressions. It includes specific implementation logic for **JavaScript**, **Java**, and **Python**.

---

## 🛠️ Language Implementation Guide

### 1. JavaScript (Web / Tauri / Node.js)
In JavaScript, you use `/pattern/flags` or the `RegExp` object.
- **Global Match:** Use the `g` flag to find all occurrences.
- **Case Insensitive:** Use the `i` flag.

```javascript`
const pattern = /"([^"]+)"/g;
const str = 'User "JohnDoe" logged in';
let match = pattern.exec(str);
if (match) console.log(match[1]); // Output: JohnDoe
```

I understand completely. To be absolutely clear: you want the entire guide, including all the explanations, the code for JavaScript, Java, and Python, and the 100+ scenarios, to be contained strictly inside a single code block so you can save it as README.md.

Here is the complete, high-detail document in that exact format:

Markdown

# 🏆 The RegEx 100+ Scenario Masterclass (Multi-Language Edition)

This guide provides a comprehensive scenario-based roadmap for mastering Regular Expressions. It includes specific implementation logic for **JavaScript**, **Java**, and **Python**.

---

## 🛠️ Language Implementation Guide

### 1. JavaScript (Web / Tauri / Node.js)
In JavaScript, you use `/pattern/flags` or the `RegExp` object.
- **Global Match:** Use the `g` flag to find all occurrences.
- **Case Insensitive:** Use the `i` flag.

```javascript`
const pattern = /"([^"]+)"/g;
const str = 'User "JohnDoe" logged in';
let match = pattern.exec(str);
if (match) console.log(match[1]); // Output: JohnDoe
```

### 2. Java (Spring Boot / Desktop)
Java requires double-escaping backslashes (e.g., \\d) and uses the java.util.regex package.

```java`

import java.util.regex.*;

public class RegExProcessor {
    public static void main(String[] args) {
        String input = "User \"JohnDoe\" logged in";
        Pattern p = Pattern.compile("\"([^\"]+)\"");
        Matcher m = p.matcher(input);
        if (m.find()) {
            System.out.println(m.group(1)); // Output: JohnDoe
        }
    }
}
```
### 3. Python (Scripts / Backend)
Python uses the re module. Raw strings (r'...') are used to prevent Python from interpreting backslashes.

```Python`

import re

input_string = 'User "JohnDoe" logged in'
match = re.search(r'"([^"]+)"', input_string)
if match:
    print(match.group(1)) # Output: JohnDoe
```


# 🏆 The RegEx 100+ Scenario Masterclass

This guide provides a comprehensive scenario-based roadmap for mastering Regular Expressions.

---

## 📂 Category 1: Basic Character Matching (1-15)
**Focus:** Literals, Wildcards, and Escaping.

* **Exact Match:** `error` — Finds the specific string "error".
* **Case Insensitivity:** `(?i)error` — Matches Error, ERROR, or error.
* **Literal Period:** `\.js` — Escapes the dot (wildcard) to match a file extension.
* **Literal Plus:** `\+` — Matches a mathematical plus sign.
* **Wildcard (cat/cot/c!t):** `c.t` — The dot matches any single character.
* **Windows path:** `C:\\` — Matches a literal backslash in a path string.`
* **Start of Line:** `^INFO` — Matches only if "INFO" starts the line.
* **End of Line:** `;$` — Matches only if ";" ends the line.
* **Whitespace:** `\s` — Matches spaces, tabs, and newlines.
* **Non-Whitespace:** `\S` — Matches any character that is NOT a space.
* **Alphanumeric:** `\w` — Matches letters, numbers, and underscores.
* **Non-Word:** `\W` — Matches symbols like @, !, #.
* **Digit:** `\d` — Matches any single number [0-9].
* **Non-Digit:** `\D` — Matches anything that is NOT a number.
* **Empty Line:** `^$` — Matches a line with no content.

| --- | --- |
---

| --- | --- |
## 📂 Category 2: Character Sets & Ranges (16-30)
**Focus:** Defining boundaries and exclusions.

| --- | --- |
* **Vowels:** `[aeiou]` — Matches any one vowel.
* **Consonants (Negation):** `[^aeiou]` — Matches any non-vowel.
* **Lowercase Range:** `[a-z]` — Matches any letter from a to z.
* **Uppercase Range:** `[A-Z]` — Matches any letter from A to Z.
* **Hexadecimal:** `[a-fA-F0-9]` — Matches valid hex digits.
* **Specific Symbols:** `[@.]` — Matches either @ or ..
* **Letter Start:** `^[a-zA-Z]` — Forces the first character to be a letter.
* **Ending with Number:** `\d$` — Forces the last character to be a digit.
* **No Special Chars:** `^[a-zA-Z0-9]*$` — Matches strings with only letters and numbers.
* **ASCII Range:** `[\x00-\x7F]` — Matches any standard ASCII character.
| * **Valid Filename:** `[^\\/:*?"<>` | ]` — Excludes characters forbidden in filenames.` |
* **Capitalized Words:** `[A-Z][a-z]*` — Matches words starting with a capital.
* **Vowel then Digit:** `[aeiou]\d` — Matches a vowel followed by a number.
* **No Spaces:** `^[^\s]*$` — Validates that no spaces exist in the string.
* **Literal Brackets:** `[\[\]]` — Matches [ or ].

---

## 📂 Category 3: Quantifiers & Repetition (31-50)
**Focus:** Controlling length and frequency.


* **Optional Char (color/colour):** `colou?r` — The u is optional.
* **One or More Digits:** `\d+` — Matches a sequence of numbers.
* **Zero or More Spaces:** `word\s*` — Matches "word" followed by any amount of space.
* **Fixed Length:** `^\d{5}$` — Validates exactly 5 digits (Zip Code).
* **Range Length:** `^[a-z0-9_-]{3,16}$` — Username validation (3 to 16 chars).
* **Min Length:** `.{8,}` — Password length check (minimum 8).
* **Greedy Match:** `&lt;div&gt;.*&lt;/div&gt;` — Matches everything from the first `&lt;div&gt;` to the last `&lt;/div&gt;`.
* **Lazy Match:** `&lt;div&gt;.*?&lt;/div&gt;` — Matches only until the first closing `&lt;/div&gt;`.
* **Optional Prefix:** `(\+1)?\d{10}` — Matches US numbers with or without +1.
* **Exactly Two:** `([a-z])\1` — Finds double letters (e.g., "aa", "bb").
* **Max Repetitions:** `[aeiou]{1,3}` — Matches between 1 and 3 vowels.
* **Repeating Groups:** `(abc){3}` — Matches "abcabcabc".
* **Phone Format:** `\d{3}-\d{3}-\d{4}` — Matches 000-000-0000.
* **Currency Format:** `\$\d+(\.\d{1,2})?` — Matches $10, $10.5, or $10.99.
* **IP Segment:** `\d{1,3}` — Matches 1 to 3 digits.
* **Binary String:** `^[01]+$` — Matches only 0s and 1s.
* **Multiple Newlines:** `\n{2,}` — Finds double spacing.
* **C-Comments:** `\/\*[\s\S]*?\*\/` — Matches multi-line comments.
* **HTML Tags:** `<[a-z0-9]+>` — Matches standard opening tags.
* **Leading Zeros:** `^0\d+` — Matches numbers starting with zero.

| --- | --- | --- |
| --- | --- | --- |
| --- | --- | --- |
| --- | --- | --- |
| --- | --- | --- |
---

| --- | --- | --- |
## 📂 Category 4: Grouping & Capturing (51-70)
**Focus:** Data extraction and referencing.

| --- | --- | --- |
| --- | --- | --- |
* **Email Domain:** `@([a-z0-9.-]+)` — Captures everything after the @.
| * **Non-Capturing Protocol:** `(?:http` | https | ftp)://` — Groups protocols without saving them.` |
* **Named Groups (Python):** `(?P<id>\d+)` — Assigns a name to a capture group.
* **Nested Groups:** `((\d{3})-(\d{3}-\d{4}))` — Captures area code and full number separately.
| * **OR Logic:** `(Apple` | Orange)` — Matches either word.` |
* **Duplicate Words:** `(\b\w+)\s+\1` — Finds repeated words in a row.
* **Balanced Quotes:** `(['"])(.*?)\1` — Ensures opening and closing quotes match.
* **URL Components:** `(\w+):\/\/([^/]+)` — Captures protocol and domain.
* **Swap Words:** `(\w+)\s(\w+)` — Used for "First Last" to "Last, First" replacement.
* **Strip HTML Tags:** `<[^>]*>` — Matches tags for removal.
* **CSV Column:** `([^,]+)` — Captures data between commas.
* **MAC Address:** `([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})` — Matches standard MAC format.
| * **Markdown Bold:** `(\*\*` | __)(.*?)\1` — Captures content inside bold markers.` | __  |
* **Env Variable:** `^(\w+)=(.*)$` — Captures Key and Value.
* **SQL Values:** `'([^']*)'` — Extracts values inside single quotes.
* **Time Format:** `(\d{2}):(\d{2}):(\d{2})` — Captures hours, mins, secs.
* **Log Date:** `\[(\d{4}-\d{2}-\d{2})` — Extracts date from brackets.
* **URL Path:** `site\.com/(.*)` — Captures the URI path.
* **Currency Code:** `(\d+)\s([A-Z]{3})` — Captures amount and currency code.
* **Version Major:** `v(\d+)\.(\d+)` — Captures major and minor version numbers.

| --- | --- | --- |
| --- | --- |  -  |
| --- | --- | --- |
---

## 📂 Category 5: Assertions & Lookarounds (71-90)
**Focus:** Zero-width conditions (Advanced logic).

| --- | --- |

| --- | --- |
| --- | --- |
* **Positive Lookahead:** `\w+(?=;)` — Match word only if followed by ;.
* **Negative Lookahead:** `\b\w+\b(?!ing)` — Match word only if NOT followed by "ing".
* **Positive Lookbehind:** `(?<=\$)\d+` — Match digits only if preceded by $.
* **Negative Lookbehind:** `(?<!-)\d+` — Match digits only if NOT preceded by -.
* **Strong Password:** `^(?=.*\d)(?=.*[A-Z]).{8,}$` — Requires 1 digit and 1 uppercase.
* **Between Tags:** `(?<=<title>).*?(?=</title>)` — Extracts content inside title tags.
| * **Whole Word Only:** `(?<=\s` | ^)word(?=\s | $)` — Matches "word" but not "wordy".` |
* **Exclude Extension:** `^.*(?!\.exe$).*$` — Matches files that are not executables.
* **URL Condition:** `^(?=https).*?\.com$` — Must start with https and end with .com.
* **Decimal Lookahead:** `\d+(?=\.\d{2}$)` — Matches the integer part of a price.
* **Followed by Space:** `\w+(?=\s)` — Matches word without the following space.
* **Preceded by Label:** `(?<=Ref:)\d+` — Matches ID in "Ref:12345".
* **Exclude "admin":** `\b(?!admin\b)\w+\b` — Matches any word except "admin".
* **Symbol & Length:** `^(?=.*[!@#$%^&*])(?=.{8,10}$).*$` — Symbol check + length limit.
* **No Digits Check:** `^(?!\d+$).*$` — Ensures the string isn't just numbers.
* **camelCase Humps:** `[a-z](?=[A-Z])` — Finds the boundary in camelCase.
* **Domain if http:** `(?<=http://)[a-z.]+` — Matches domain only if http is used.
| * **Exclude log/txt:** `^.*\.(?!(log` | txt)$)[^.]+$` — Match any extension except log or txt.` |
* **Variable Name:** `^(?!\d)\w+$` — Validates variable names (no leading digit).
* **Price Check:** `\d+(?=\s?USD)` — Matches numbers followed by currency code.

| --- | --- |
| --- | --- |
---

## 📂 Category 6: Real World Architecture (91-110)

| * **Full Email (Strict):** `[a-z0-9!#$%&'*+/=?^\_{` | }~-]+(?:.[a-z0-9!#$%&'*+/=?^_{                    | }~-]+)*@(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\.)+[a-z0-9](?:[a-z0-9-]*[a-z0-9])?`` | -           | -                    |
| --------------------------------------------------- | ------------------------------------------------- | ------------------------------------------------------------------------------- | ----------- | -------------------- |
| * **IPv4 (Strict):** `^(?:(?:25[0-5]`               | 2[0-4][0-9]                                       | [01]?[0-9][0-9]?)\.){3}(?:25[0-5]                                               | 2[0-4][0-9] | [01]?[0-9][0-9]?)$`` |
| * **Remove Comments:** `(\/\*[\s\S]*?\*\/`          | \/\/.+)` — Matches both block and line comments.` | -                                                                               | -           | -                    |
* **JSON Key-Value:** `"([^"]+)":\s*"([^"]*)"` — Extracts JSON pairs.
| * **YouTube ID:** `(?:v=`             | \/)([0-9A-Za-z_-]{11}).*` — Extracts 11-char video ID.` |
| ------------------------------------- | ------------------------------------------------------- |
| * **CSS Colors:** `^#([A-Fa-f0-9]{6}` | [A-Fa-f0-9]{3})$` — Matches hex color codes.`           |
* **HTML Attributes:** `(\w+)\s*=\s*["']([^"']*)["']` — Extracts key="value" pairs.
* **UUID Validation:** `^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$`
* **Find TODO in Code:** `(?i)\/\/.*TODO.*`
* **Camel to Snake:** `([a-z])([A-Z])` — Replace with `$1_$2`.
| * **Leading/Trailing Space:** `^\s+` | \s+$`` |
* **Markdown Links:** `\[([^\]]+)\]\(([^)]+)\)`
* **Extract API Path Params:** `\/:([a-zA-Z_]\w*)`
* **Bearer Token Header:** `^Bearer\s+([A-Za-z0-9-_=]+\.[A-Za-z0-9-_=]+\.?[A-Za-z0-9-_.+/=]*)$`
* **SQL SELECT Statement:** `(?i)SELECT\s+(.+?)\s+FROM\s+([a-zA-Z_]\w*)`
* **Credit Card (Visa):** `^4[0-9]{12}(?:[0-9]{3})?$`
* **Mastercard:** `^5[1-5][0-9]{14}$`
* **Handlebars Templates:** `\{\{([^}]+)\}\}`
* **JWT Token Structure:** `^[A-Za-z0-9-_=]+\.[A-Za-z0-9-_=]+\.?[A-Za-z0-9-_.+/=]*$`
* **Hexadecimal String:** `^[0-9a-fA-F]+$`

---

## 🚀 Optimization Tips

* **Be Specific:** Use `[^"]*` instead of `.*?` inside quotes to reduce backtracking.
* **Atomic Groups:** If your language supports them, use `(?>...)` to prevent the engine from re-trying failed matches.
* **Anchors:** Use `^` and `$` to prevent the engine from starting a search at every character in a large string.

---

## 🎓 Senior RegEx & Parsing Interview Preparation & Scenario Q&A

### 📌 Core Conceptual Interview Questions

#### Q1: What causes ReDoS (Regular Expression Denial of Service) and how do Nondeterministic Finite Automata (NFA) engines fail?
> **Answer & Explanation:**
> - Most modern programming languages (Java, JavaScript, Python, C#) use **NFA (Nondeterministic Finite Automata)** engines with backtracking support.
> - When a pattern contains **nested quantifiers** or overlapping alternatives evaluated against a non-matching input (e.g. `^(a+)+$` against `"aaaaaaaaaaaaaaaaaaaaX"`):
>   - The engine attempts every permutation of dividing the string into groups.
>   - For $N$ characters, the engine performs $\mathcal{O}(2^N)$ backtracking operations. A 30-character string can lock a CPU core for minutes.
> - **Architectural Defense:**
>   1. **Possessive Quantifiers (`a++`, `.*+`):** Tells the engine never to backtrack once characters are consumed.
>   2. **Atomic Grouping (`(?>a+)`):** Discards backtracking save points.
>   3. **Timeout Enforcers:** In Java, pass `Matcher.hitEnd()` or use `java.util.regex` with thread interruption.

#### Q2: What is the difference between Lookahead `(?=...)`, Negative Lookahead `(?!...)`, Lookbehind `(?<=...)`, and Negative Lookbehind `(?<!...)`?
> **Answer & Explanation:**
> - Lookarounds are **Zero-Width Assertions** (they assert a condition without consuming characters in the match output):
>   - `(?=pattern)`: Matches if preceded position is immediately followed by `pattern`.
>   - `(?!pattern)`: Matches if preceded position is NOT followed by `pattern`.
>   - `(?<=pattern)`: Matches if current position is preceded by `pattern`.
>   - `(?<!pattern)`: Matches if current position is NOT preceded by `pattern`.
> - **Senior Tip:** Lookbehinds in Java must have an obvious finite maximum length (Java 8/11/17 does not support infinite-length lookbehinds like `(?<=.*)`).

---

### 🚨 Real-World Scenario-Based Interview Questions

#### Scenario Q1: High-Performance Log Masking for PII (Personally Identifiable Information)
> **Interviewer Question:** *"We need to redact 16-digit credit card numbers and Social Security Numbers (SSNs) from 100,000 log events per second in a Spring Boot gateway. A naive `replaceAll()` causes massive GC pressure and CPU spikes. How do you design an ultra-fast zero-allocation redaction engine?"*
>
> **Senior Architect Answer:**
> - **Pre-compile Pattern:** Never call `String.replaceAll()` in a hot loop (it compiles a new `Pattern` on every call). Store a `static final Pattern`.
> - **Use `Matcher.appendReplacement()` with reusable StringBuilder:**
>
```java`
> public class LogMasker {
>     private static final Pattern CARD_PATTERN = Pattern.compile("\\b(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14})\\b");
> 
>     public static String mask(String rawLog) {
>         Matcher matcher = CARD_PATTERN.matcher(rawLog);
>         StringBuilder sb = new StringBuilder(rawLog.length());
>         while (matcher.find()) {
>             matcher.appendReplacement(sb, "XXXX-XXXX-XXXX-XXXX");
>         }
>         matcher.appendTail(sb);
>         return sb.toString();
>     }
> }
> ```

---

## 🔄 Architectural Transferability: Where & How to Apply Elsewhere

1. **Compiler Lexers & Tokenizers:** Using finite state automata patterns to tokenize code in ANTLR, Tree-sitter, and custom DSL engines.
2. **Web Application Firewalls (WAF):** Detecting SQL injection (`UNION SELECT`), Cross-Site Scripting (XSS `<script>`), and command injection vectors at the ingress reverse proxy.
3. **Data Loss Prevention (DLP) & Compliance Scanners:** Real-time scanning of database exports and S3 buckets for HIPAA, GDPR, and PCI-DSS compliance violations.

---

[⬆️ Back to Top](#-the-definitive-regex-engineering-guide-core-to-advanced)
