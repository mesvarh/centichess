package com.mtk.centichess.openings

import com.mtk.centichess.chess.PieceColor

data class OpeningVariation(
    val id: String,
    val name: String,
    val eco: String,
    val movesSan: List<String>,
    val description: String,
    val keyIdea: String
)

data class OpeningBookGroup(
    val id: String,
    val title: String,
    val eco: String,
    val category: String, // "1.e4 Open", "1.e4 Semi-Open", "1.d4 Closed", "Flank"
    val side: PieceColor, // WHITE or BLACK
    val description: String,
    val variations: List<OpeningVariation>
)

data class OpeningsTabUiState(
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val groups: List<OpeningBookGroup> = CURATED_OPENINGS_LIBRARY,
    val selectedGroup: OpeningBookGroup? = null,
    val selectedVariation: OpeningVariation? = null
) {
    val filteredGroups: List<OpeningBookGroup>
        get() {
            return groups.filter { group ->
                val matchesCategory = selectedCategory == "All" || group.category.equals(selectedCategory, ignoreCase = true)
                val matchesQuery = searchQuery.isBlank() ||
                    group.title.contains(searchQuery, ignoreCase = true) ||
                    group.eco.contains(searchQuery, ignoreCase = true) ||
                    group.description.contains(searchQuery, ignoreCase = true) ||
                    group.variations.any { it.name.contains(searchQuery, ignoreCase = true) || it.movesSan.any { m -> m.contains(searchQuery, ignoreCase = true) } }
                matchesCategory && matchesQuery
            }
        }
}

val CURATED_OPENINGS_LIBRARY = listOf(
    OpeningBookGroup(
        id = "italian_game",
        title = "Italian Game",
        eco = "C50",
        category = "1.e4 Open",
        side = PieceColor.WHITE,
        description = "One of the oldest and most classical opening systems. Begins 1.e4 e5 2.Nf3 Nc6 3.Bc4, focusing on rapid development and pressure on f7.",
        variations = listOf(
            OpeningVariation(
                id = "italian_main",
                name = "Giuoco Piano (Deep Main Line)",
                eco = "C50",
                movesSan = listOf(
                    "e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "c3", "Nf6",
                    "d4", "exd4", "cxd4", "Bb4+", "Nc3", "Nxe4", "O-O", "Bxc3",
                    "d5", "Bf6", "Re1", "Ne7", "Rxe4", "d6", "Bg5", "Bxg5",
                    "Nxg5", "O-O", "Qh5", "h6", "Rh4", "Nf5", "Re4", "Qxg5",
                    "Qxg5", "hxg5", "fxg4", "Nh4"
                ),
                description = "The deep tactical main line of the Giuoco Piano where both sides launch fierce central and flank battles up to move 18+.",
                keyIdea = "Control the center with pawns, sacrifice material for initiative, and exploit Black's king safety."
            ),
            OpeningVariation(
                id = "italian_two_knights",
                name = "Two Knights Defense (Master Line)",
                eco = "C55",
                movesSan = listOf(
                    "e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5", "d5",
                    "exd5", "Na5", "Bb5+", "c6", "dxc6", "bxc6", "Be2", "h6",
                    "Nf3", "e4", "Ne5", "Qc7", "d4", "exd3", "Nxd3", "Bd6",
                    "O-O", "O-O", "Nd2", "Re8", "Re1", "Bf5", "Nf1", "Rad8"
                ),
                description = "A highly combative line where Black sacrifices a pawn for active piece counterplay and long-term initiative.",
                keyIdea = "Target f7 directly with Knight and Bishop while White coordinates defenses against Black's active pieces."
            ),
            OpeningVariation(
                id = "italian_fried_liver",
                name = "Fried Liver Attack (Full Line)",
                eco = "C57",
                movesSan = listOf(
                    "e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5", "d5",
                    "exd5", "Nxd5", "Nxf7", "Kxf7", "Qf3+", "Ke6", "Nc3", "Nb4",
                    "Qe4", "c6", "a3", "Na6", "d4", "Nac7", "O-O", "Be7",
                    "Re1", "Bf6", "Bf4", "Kf7", "Rad1", "Nd5", "Nxd5", "cxd5"
                ),
                description = "A ferocious tactical sacrifice on f7 forcing Black's king on an adventurous march into the center.",
                keyIdea = "Expose Black's monarch and coordinate heavy pieces for a crushing attack along open files."
            )
        )
    ),
    OpeningBookGroup(
        id = "sicilian_defense",
        title = "Sicilian Defense",
        eco = "B20",
        category = "1.e4 Semi-Open",
        side = PieceColor.BLACK,
        description = "Black's most dynamic and combative response to 1.e4, fighting for an asymmetrical position and counter-chances.",
        variations = listOf(
            OpeningVariation(
                id = "sicilian_najdorf",
                name = "Najdorf Variation (Main Line)",
                eco = "B90",
                movesSan = listOf(
                    "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6",
                    "Nc3", "a6", "Bg5", "e6", "f4", "Qb6", "Qd2", "Qxb2",
                    "Nb3", "Qa3", "Bxf6", "gxf6", "Be2", "h5", "O-O", "Nc6",
                    "Kh1", "Bd7", "f5", "O-O-O", "fxe6", "fxe6", "Rxf6", "Ne5"
                ),
                description = "The gold standard of defenses against 1.e4 featuring sharp poisoned pawn variations and dynamic counterplay.",
                keyIdea = "Prevent b5 knight intrusions, create queenside pressure, and mount counterattacks against White's center."
            ),
            OpeningVariation(
                id = "sicilian_dragon",
                name = "Dragon Variation (Yugoslav Attack)",
                eco = "B70",
                movesSan = listOf(
                    "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6",
                    "Nc3", "g6", "Be3", "Bg7", "f3", "O-O", "Qd2", "Nc6",
                    "Bc4", "Bd7", "O-O-O", "Rc8", "Bb3", "Ne5", "h4", "h5",
                    "Kb1", "Nc4", "Bxc4", "Rxc4", "g4", "b5", "h5", "b4"
                ),
                description = "The quintessential sharp opening featuring opposite-side castling and furious pawn storms.",
                keyIdea = "Storm the h-file for White while Black launches devastating counterattacks on the queenside."
            )
        )
    ),
    OpeningBookGroup(
        id = "queens_gambit",
        title = "Queen's Gambit",
        eco = "D06",
        category = "1.d4 Closed",
        side = PieceColor.WHITE,
        description = "One of White's most robust and positionally sound openings starting with 1.d4 d5 2.c4.",
        variations = listOf(
            OpeningVariation(
                id = "qgd_orthodox",
                name = "Queen's Gambit Declined (Orthodox Main Line)",
                eco = "D60",
                movesSan = listOf(
                    "d4", "d5", "c4", "e6", "Nc3", "Nf6", "Bg5", "Be7",
                    "e3", "O-O", "Nf3", "Nbd7", "Rc1", "c6", "Qc2", "a6",
                    "cxd5", "exd5", "Bd3", "Re8", "O-O", "Ne4", "Bxe7", "Qxe7",
                    "Bxe4", "dxe4", "Nd2", "Nf6", "Nc4", "Bf5", "f3", "Rad8"
                ),
                description = "The bedrock of classical positional chess, featuring harmonious piece play and deep strategic maneuvering.",
                keyIdea = "Control central squares, complete harmonious development, and execute pressure on hanging pawns."
            ),
            OpeningVariation(
                id = "slav_defense",
                name = "Slav Defense (Main Line)",
                eco = "D10",
                movesSan = listOf(
                    "d4", "d5", "c4", "c6", "Nf3", "Nf6", "Nc3", "dxc4",
                    "a4", "Bf5", "e3", "e6", "Bxc4", "Bb4", "O-O", "O-O",
                    "Qe2", "Nbd7", "Rd1", "Qe7", "Nh4", "Bg6", "Nxg6", "hxg6",
                    "e4", "e5", "d5", "Bxc3", "bxc3", "cxd5", "Ba3", "Qe6"
                ),
                description = "Extremely solid structure where Black supports d5 with c6 without locking in the light bishop.",
                keyIdea = "Maintain a resilient pawn chain while utilizing active piece exchanges and queenside pressure."
            )
        )
    ),
    OpeningBookGroup(
        id = "ruy_lopez",
        title = "Ruy Lopez (Spanish Game)",
        eco = "R60",
        category = "1.e4 Open",
        side = PieceColor.WHITE,
        description = "The Spanish Game starting 1.e4 e5 2.Nf3 Nc6 3.Bb5, putting indirect pressure on Black's center.",
        variations = listOf(
            OpeningVariation(
                id = "ruy_closed",
                name = "Closed Ruy Lopez (Morphy Defense Deep Line)",
                eco = "C84",
                movesSan = listOf(
                    "e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4", "Nf6",
                    "O-O", "Be7", "Re1", "b5", "Bb3", "d6", "c3", "O-O",
                    "h3", "Nb8", "d4", "Nbd7", "Nbd2", "Bb7", "Bc2", "Re8",
                    "a4", "Bf8", "b3", "c6", "Ba3", "Qc7", "Bd3", "Rad8"
                ),
                description = "A strategic masterclass of maneuvering, pawn tension, and deep long-term positional planning.",
                keyIdea = "Maneuver pieces behind pawn chains, prepare central breaks, and exploit subtle spatial advantages."
            )
        )
    ),
    OpeningBookGroup(
        id = "caro_kann",
        title = "Caro-Kann Defense",
        eco = "B10",
        category = "1.e4 Semi-Open",
        side = PieceColor.BLACK,
        description = "A rock-solid defense starting 1.e4 c6, preparing d5 with a secure pawn chain.",
        variations = listOf(
            OpeningVariation(
                id = "caro_advance",
                name = "Advance Variation (Main Line)",
                eco = "B12",
                movesSan = listOf(
                    "e4", "c6", "d4", "d5", "e5", "Bf5", "Nf3", "e6",
                    "Be2", "c5", "O-O", "Nc6", "c3", "Qb6", "dxc5", "Bxc5",
                    "b4", "Be7", "a4", "Nh6", "a5", "Qc7", "Bxh6", "gxh6",
                    "Qd2", "Bf8", "Na3", "a6", "b5", "Nxa5", "bxc6", "bxc6"
                ),
                description = "White claims space in the center while Black develops the light bishop outside the chain and counter-attacks.",
                keyIdea = "Undermine White's advanced e5 pawn with c5/Qb6 breaks and exploit queenside weaknesses."
            )
        )
    ),
    OpeningBookGroup(
        id = "kings_indian",
        title = "King's Indian Defense",
        eco = "E60",
        category = "1.d4 Closed",
        side = PieceColor.BLACK,
        description = "An uncompromising hypermodern defense where Black allows White a broad center before counter-attacking.",
        variations = listOf(
            OpeningVariation(
                id = "kid_classical",
                name = "Classical Variation (Main Battleground)",
                eco = "E97",
                movesSan = listOf(
                    "d4", "Nf6", "c4", "g6", "Nc3", "Bg7", "e4", "d6",
                    "Nf3", "O-O", "Be2", "e5", "O-O", "Nc6", "d5", "Ne7",
                    "Ne1", "Nd7", "Nd3", "f5", "f3", "f4", "b4", "g5",
                    "c5", "Ng6", "a4", "Nf6", "Ba3", "Rf7", "cxd5", "cxd5",
                    "Rc1", "Bf8", "Qb3", "Rg7", "b5", "b6"
                ),
                description = "The legendary main battleground of the King's Indian where both sides storm opposite flanks.",
                keyIdea = "White attacks on the queenside (c5/b4) while Black storms the kingside (f5/f4) with mating threats."
            )
        )
    ),
    OpeningBookGroup(
        id = "french_defense",
        title = "French Defense",
        eco = "C00",
        category = "1.e4 Semi-Open",
        side = PieceColor.BLACK,
        description = "A solid, resilient defense starting 1.e4 e6, locking the center and countering on the wings.",
        variations = listOf(
            OpeningVariation(
                id = "french_winawer",
                name = "Winawer Variation (Main Line)",
                eco = "C15",
                movesSan = listOf(
                    "e4", "e6", "d4", "d5", "Nc3", "Bb4", "e5", "c5",
                    "a3", "Bxc3+", "bxc3", "Ne7", "a4", "Nbc6", "Nf3", "Qc7",
                    "Bd3", "c4", "Be2", "Bd7", "O-O", "O-O-O", "Ba3", "f6",
                    "Re1", "Ng6", "Bd6", "Qa5", "Qb1", "Rdg8", "h4", "fxe5"
                ),
                description = "A sharp, complex battle where Black pins the knight and attacks the d4 pawn.",
                keyIdea = "Create asymmetrical pawn structures, blockade central squares, and launch counterplay on the flanks."
            )
        )
    ),
    OpeningBookGroup(
        id = "london_system",
        title = "London System",
        eco = "A48",
        category = "1.d4 Closed",
        side = PieceColor.WHITE,
        description = "A foolproof, highly solid opening system for White starting 1.d4, Nf3, Bf4, e3, c3.",
        variations = listOf(
            OpeningVariation(
                id = "london_main",
                name = "Standard London Setup (Deep Line)",
                eco = "A48",
                movesSan = listOf(
                    "d4", "Nf6", "Bf4", "d5", "e3", "c5", "c3", "Nc6",
                    "Nf3", "e6", "Nbd2", "Be7", "h3", "O-O", "Bd3", "b6",
                    "O-O", "Bb7", "Qe2", "Rc8", "Rfd1", "Qe8", "Ne5", "Nxe5",
                    "Bxe5", "Nd7", "Bg3", "f5", "Nf3", "Bf6", "a4", "Qe7"
                ),
                description = "Involves a pyramid pawn structure with d4, e3, c3 and Bf4 development leading to rich middlegame plans.",
                keyIdea = "Solid triangular setup immune to tactical surprises with harmonious piece coordination and kingside pressure."
            )
        )
    )
)
