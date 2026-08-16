# Correct-AutoCorrect

A Hebrew + English Android keyboard that actually corrects your text — built as a fork of
[HeliBoard](https://github.com/Helium314/HeliBoard) (itself based on AOSP / OpenBoard). It looks and
feels like Gboard, works fully offline for everyday typing, and adds an **optional AI "Fix sentence"**
button powered by Google Gemini for whole-sentence correction of mixed Hebrew/English text.

> Why a new keyboard and not "fix Gboard"? Gboard is closed-source and Android gives no third-party
> app a way to change another keyboard's suggestions. The only real way to fix autocorrect is to be
> the keyboard. So this is a real keyboard you install and switch to.

## What makes it better than Gboard

Built around the most common Gboard complaints:

| Gboard pain point | What we do |
|---|---|
| Suggests the wrong language when you type in two | Bundles an offline **Hebrew** dictionary (~470k words) alongside English and uses HeliBoard's multilingual engine so each language is corrected from its own dictionary. |
| Over-aggressive autocorrect that changes correct words | **Backspace immediately reverts** an autocorrection (on by default), plus a tunable confidence threshold. |
| Random mid-sentence capitalization | Conservative auto-capitalization you can toggle. |
| Misspellings you deleted keep coming back | Personal/user-history dictionary with a proper blacklist. |
| Refuses to type / suggest swear words | **Profanity is allowed by default.** Your words, your choice — no censoring or "helpful" replacements. |
| Doesn't learn how *you* type | Personalized (user-history) dictionaries are on by default and learn your words and n-grams as you type. |
| Can't fix a whole sentence | Optional **"Fix sentence" (AI)** toolbar button — see below. |

## The optional AI "Fix sentence" feature

A magic-wand button on the keyboard toolbar sends the text you've typed to Google **Gemini** and
replaces it with a corrected version — good for grammar, punctuation, their/there, and Hebrew that
autocorrect alone won't catch. It is:

- **Off by default and opt-in.** Nothing is sent anywhere until *you* paste an API key and tap the button.
- **Bilingual.** The prompt keeps Hebrew as Hebrew and English as English and preserves your meaning, tone, emojis and line breaks.
- **Uncensored.** Safety filters are set to not block profanity, matching the keyboard's stance.
- **The only online part.** Everything else works with no network at all.

### Setting up your Gemini key

1. Get a free key at [aistudio.google.com/app/apikey](https://aistudio.google.com/app/apikey).
2. Open **"Fix sentence (AI)"** from your app drawer (or just tap the wand button on the keyboard once — with no key set it opens this screen).
3. Paste the key, optionally change the model (default `gemini-2.0-flash`), and Save.
4. Type something, then tap the wand. Don't like the result? Backspace / Undo reverts it.

## Building the APK

Requirements: JDK 17+, Android SDK with **platform 36**, **build-tools 36**, **NDK `28.0.13004108`**, and **CMake 3.22.1**
(HeliBoard's suggestion engine is native C++). Point the build at your SDK via `local.properties`:

```
sdk.dir=/path/to/android-sdk
```

Then:

```
./gradlew :app:assembleDebug
```

The APK is produced at `app/build/outputs/apk/debug/`. Install it, then enable the keyboard in
Android Settings → System → Languages & input → On-screen keyboards, and switch to it. Add **Hebrew**
and **English** as languages and turn on multilingual typing to type both without switching.

## Privacy note

Stock HeliBoard requests no internet permission. This fork adds `android.permission.INTERNET` **solely**
for the opt-in Gemini feature. With no API key set, the keyboard never touches the network.

## Credits & license

This project is a fork of **[HeliBoard](https://github.com/Helium314/HeliBoard)** by Helium314 and
contributors, based on the **AOSP** keyboard and **OpenBoard**. Enormous credit to those projects —
the original README is preserved as [`README-HeliBoard.md`](README-HeliBoard.md).

Licensed under **GPL-3.0-only** (see [`LICENSE`](LICENSE)), with AOSP-derived parts under Apache-2.0
([`LICENSE-Apache-2.0`](LICENSE-Apache-2.0)) and the icon under CC-BY-SA-4.0
([`LICENSE-CC-BY-SA-4.0`](LICENSE-CC-BY-SA-4.0)). Added code in this fork is GPL-3.0-only.
