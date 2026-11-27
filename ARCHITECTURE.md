# Rukn Chess (`ركن للشطرنج`) — Architecture & Build Guide

Rukn Chess is a 100% offline-first Native Android chess platform built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Room**, **DataStore**, and a modular multi-project Gradle architecture with an integrated C++ Stockfish/UCI JNI wrapper.

## 1. Zero-Internet Guarantee
- `AndroidManifest.xml` declares **zero `INTERNET` permission** (verified automatically in `ExampleRobolectricTest`).
- Zero cloud AI APIs, zero external servers, zero login/accounts, zero Firebase runtime calls, and zero ads.
- All game history, openings, puzzles, move classifications, bot calibration benchmarks, and player preferences are stored strictly on-device via Room SQLite (`rukn_chess_local.db`) and Jetpack Preferences DataStore (`rukn_chess_prefs`).

## 2. Modular Gradle Structure
1. **`:chess-core` (`chess-core/src/main/java/com/example/chess/core/`)**
   - Pure UI-independent chess rules core:
     - `ChessTypes.kt`, `Zobrist.kt`, `ChessPosition.kt` (64-square board + incremental Zobrist hashing + variant state)
     - `MoveGenerator.kt` (strict legal move generation, castling through/out-of/into check checks, horizontal En Passant pin checks, 4 promotions, checkmate, stalemate, 50-move rule, insufficient material)
     - `Chess960.kt` (all 960 Scharnagl starting positions + Chess960 castling)
     - `FenCodec.kt`, `SanCodec.kt`, `PgnCodec.kt`, `GameController.kt` (undo/redo stack, threefold repetition table, PGN import/export)
2. **`:chess-engine` (`chess-engine/src/main/`)**
   - **Kotlin UCI Interface (`UciProtocol.kt`)**:
     - Sealed `UciCommand` (`Uci`, `IsReady`, `UciNewGame`, `SetOption`, `Position`, `Go`, `Stop`, `Quit`) and `UciEvent` (`Id`, `UciOk`, `ReadyOk`, `Info`, `BestMove`).
     - `UciEngineInterface` & `RuknUciClient`: asynchronous UCI event flow + synchronous evaluation API supporting `MultiPV`, WDL probabilities, depth/time budgets, and threads/hash options.
   - **Built-in Bitboard UCI Search (`SearchEngine.kt`, `Evaluation.kt`, `UciEngineAdapter.kt`)**:
     - Iterative deepening Alpha-Beta / PVS with Quiescence Search, Transposition Table, Killer/History heuristics, Null-Move Pruning, Tapered PeSTO-inspired Middlegame/Endgame evaluation, Mobility, King Safety, and Passed Pawns.
   - **C++ Stockfish / UCI JNI Wrapper (`chess-engine/src/main/cpp/`)**:
     - `CMakeLists.txt`, `uci_bridge.h`, `uci_bridge.cpp`, `stockfish_jni.cpp`, and Kotlin `NativeStockfishBridge.kt`.
     - `chess-engine/build.gradle.kts` checks `ANDROID_SDK_ROOT/ndk` & `ANDROID_SDK_ROOT/cmake` dynamically:
       - When building in an environment without NDK pre-installed, `BuildConfig.HAS_NATIVE_NDK` is `false` and `RuknUciClient` transparently operates via the built-in Bitboard UCI engine with full UCI protocol compliance.
       - In a local Android Studio environment with NDK + CMake installed, `externalNativeBuild` compiles `librukn_stockfish_jni.so`. Dropping upstream Stockfish C++ sources into `chess-engine/src/main/cpp/stockfish/` activates `HAS_EMBEDDED_STOCKFISH=1` automatically.
   - **Bot Elo System & Calibration (`BotProfiles.kt`, `EngineBenchmark.kt`)**:
     - 100–3200 Elo range with 10 distinct bot styles and human-like oversight modeling at low ratings.
     - `EngineBenchmark` executes real calibration matches across balanced ECO openings against fixed-depth anchors and reports `Verified Rating ± 95% CI`.
3. **`:app` (`app/src/main/java/com/example/`)**
   - **Bilingual AI Coach (`chess/coach/`)**:
     - `FenTacticalCoachEngine.kt` takes raw FEN strings + `EngineAnalysis` and produces categorized tactical/strategic insights (`FORK`, `PIN`, `HANGING_PIECE`, `KING_SAFETY`, `BACK_RANK_THREAT`, `PASSED_PAWN`, `OPEN_FILE`, `OPPOSITION`, `OUTPOST`, `CENTER_CONTROL`) in both **English** and **Arabic** using a fast deterministic template engine independent of LLMs.
     - `TacticalKnowledgeSystem.kt`, `AiCoachService.kt`, `LocalInferenceEngine.kt`, and `OfflineVoiceCoach` (Android `TextToSpeech` with EN/AR).
   - **Move Classification (`chess/classification/MoveClassifier.kt`)**:
     - 11 classes (`Brilliant !!`, `Great !`, `Best ★`, `Excellent ✓`, `Good •`, `Book 📖`, `Forced →`, `Inaccuracy ?!`, `Mistake ?`, `Miss ✕`, `Blunder ??`) driven by win-expectancy delta `W(cp) = 1 / (1 + 10^(-cp/400))` plus sound sacrifice verification.
   - **Platform Modules**:
     - `OpeningDatabase.kt` (local ECO book & tactical ideas), `PuzzleCatalog.kt` (15 categories, Daily/Rush/Survival/Streak + offline `PuzzleGenerator`), `GameReviewer.kt` (accuracy, phase accuracies, critical moments), `SoundEngine.kt` (procedural PCM `AudioTrack` synthesis), `BoardAndPieceThemes.kt` (15 board themes + 10 Canvas piece sets), `DatabaseLayer.kt` & `UserPreferencesRepository.kt`.
   - **UI (`chess/ui/` & `MainActivity.kt`)**:
     - Jetpack Compose + Material 3 with adaptive `NavigationBar` (`<600dp`) / `NavigationRail` (`>=600dp`), full RTL (`LayoutDirection.Rtl`) support for Arabic, custom fonts (`Playfair Display`, `Cairo`, `Plus Jakarta Sans`, `JetBrains Mono`), and edge-to-edge insets.

## 3. Automated Verification
Run all unit and Robolectric tests locally via:
```bash
gradle :chess-core:testDebugUnitTest :chess-engine:testDebugUnitTest :app:testDebugUnitTest
```
