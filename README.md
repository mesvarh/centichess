# Centichess (Android)

Centichess is a native Kotlin and Jetpack Compose chess game analyzer inspired by the https://github.com/cooper-ross/centichess web application.

## Features

- **Chessboard & Navigation**: Interactive 8x8 board with tap and drag-and-drop moves, legal move indicators, promotion picker, square highlights and arrows, move sounds, coordinate labels, flip board, and full move-tree variation branching.
- **On-Device Stockfish Analysis**: Local Stockfish (`17 Lite`, `16 NNUE`, `16 Lite`, `11`) MultiPV=3 position and full-game analysis with configurable depth (`2`–`24`), animated evaluation bar, and automatic fallback.
- **Game Report & Classification**: Move classifications (Brilliant, Great, Perfect, Excellent, Good, Theory, Forced, Inaccuracy, Mistake, Miss, Blunder), interactive evaluation graph, accuracy percentages, phase-by-phase grades (Opening, Middlegame, Endgame), and estimated Elo.
- **Game Importing**: Search and filter Chess.com and Lichess games, or paste/upload `.pgn` files directly.
- **Customization**: 6 board color presets, custom RGB square colors, and 36 SVG piece sets persisted locally with Jetpack DataStore.
