package com.mtk.centichess.data

import com.mtk.centichess.chess.ChessBoard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class GamesRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val avatarCache = ConcurrentHashMap<String, String>()

    suspend fun fetchChessComGames(username: String): List<GameListItem> = withContext(Dispatchers.IO) {
        val encodedUser = URLEncoder.encode(username.trim(), "UTF-8")
        val archivesUrl = "https://api.chess.com/pub/player/$encodedUser/games/archives"
        val archivesBody = executeGet(archivesUrl)
            ?: throw IllegalStateException("Failed to fetch Chess.com archives")
        val archivesArr = JSONObject(archivesBody).optJSONArray("archives") ?: return@withContext emptyList()
        if (archivesArr.length() == 0) return@withContext emptyList()

        // Fetch newest archives first (up to last 12 months initially for fast responsiveness)
        val archiveUrls = (0 until archivesArr.length())
            .map { archivesArr.getString(it) }
            .sortedDescending()
            .take(12)

        val games = coroutineScope {
            archiveUrls.map { url ->
                async {
                    try {
                        val body = executeGet(url) ?: return@async emptyList<GameListItem>()
                        val gamesArr = JSONObject(body).optJSONArray("games") ?: return@async emptyList()
                        val list = mutableListOf<GameListItem>()
                        for (i in 0 until gamesArr.length()) {
                            val obj = gamesArr.getJSONObject(i)
                            parseChessComGame(obj, username)?.let { list.add(it) }
                        }
                        list
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
            }.awaitAll().flatten()
        }

        games.sortedByDescending { it.endTimeSeconds }
    }

    suspend fun fetchLichessGames(
        username: String,
        maxGames: Int = 15,
        untilTimestampMs: Long? = null
    ): Pair<List<GameListItem>, Long?> = withContext(Dispatchers.IO) {
        val encodedUser = URLEncoder.encode(username.trim(), "UTF-8")
        val urlBuilder = StringBuilder("https://lichess.org/api/games/user/$encodedUser")
            .append("?max=").append(maxGames)
            .append("&pgnInJson=true&clocks=true&evals=true&opening=true")
        if (untilTimestampMs != null) {
            urlBuilder.append("&until=").append(untilTimestampMs)
        }

        val request = Request.Builder()
            .url(urlBuilder.toString())
            .header("Accept", "application/x-ndjson")
            .header("User-Agent", "CentichessAndroid/1.0")
            .build()

        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to fetch Lichess games: ${response.code}")
            }
            response.body?.string().orEmpty()
        }

        val lines = body.trim().lines().filter { it.isNotBlank() }
        val items = mutableListOf<GameListItem>()
        var oldestCreatedAt: Long? = null
        for (line in lines) {
            val obj = JSONObject(line)
            val createdAt = obj.optLong("createdAt", 0L)
            if (createdAt > 0L) {
                oldestCreatedAt = createdAt
            }
            items.add(parseLichessGame(obj, username))
        }
        items to oldestCreatedAt
    }

    suspend fun fetchLastGamesForFixer(
        username: String,
        platform: Platform,
        limit: Int = 50
    ): List<GameListItem> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        require(cleanUser.isNotBlank()) { "Please enter a username" }

        when (platform) {
            Platform.LICHESS -> {
                val encodedUser = URLEncoder.encode(cleanUser, "UTF-8")
                val url = "https://lichess.org/api/games/user/$encodedUser" +
                    "?max=$limit&pgnInJson=true&opening=true" +
                    "&perfType=ultraBullet,bullet,blitz,rapid,classical,correspondence"

                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/x-ndjson")
                    .header("User-Agent", "CentichessAndroid/1.0")
                    .build()

                val body = client.newCall(request).execute().use { response ->
                    if (response.code == 404) {
                        throw IllegalStateException("Lichess user \"$cleanUser\" not found.")
                    }
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Lichess returned HTTP ${response.code}.")
                    }
                    response.body?.string().orEmpty()
                }

                body.trim().lines()
                    .filter { it.isNotBlank() }
                    .mapNotNull { line ->
                        runCatching {
                            val obj = JSONObject(line)
                            val variant = obj.optString("variant", "standard")
                            if (variant != "standard") return@mapNotNull null
                            val item = parseLichessGame(obj, cleanUser)
                            if (item.pgn.isNullOrBlank()) null else item
                        }.getOrNull()
                    }
                    .take(limit)
            }

            Platform.CHESSCOM -> {
                val encodedUser = URLEncoder.encode(cleanUser.lowercase(), "UTF-8")
                val archivesUrl = "https://api.chess.com/pub/player/$encodedUser/games/archives"
                val archivesBody = executeGetOrThrow(archivesUrl, "Chess.com user \"$cleanUser\" not found.")
                val archivesArr = JSONObject(archivesBody).optJSONArray("archives")
                    ?: return@withContext emptyList()

                val archiveUrls = (0 until archivesArr.length())
                    .map { archivesArr.getString(it) }
                    .sortedDescending()

                val collected = mutableListOf<GameListItem>()
                for (archiveUrl in archiveUrls) {
                    if (collected.size >= limit) break
                    val body = executeGet(archiveUrl) ?: continue
                    val gamesArr = JSONObject(body).optJSONArray("games") ?: continue
                    val monthGames = mutableListOf<GameListItem>()
                    for (i in 0 until gamesArr.length()) {
                        val obj = gamesArr.getJSONObject(i)
                        if (obj.optString("rules", "chess") != "chess") continue
                        parseChessComGame(obj, cleanUser)?.let { monthGames.add(it) }
                    }
                    monthGames.sortByDescending { it.endTimeSeconds }
                    collected.addAll(monthGames)
                }

                collected.sortedByDescending { it.endTimeSeconds }.take(limit)
            }

            Platform.PGN -> {
                val pgnText = username.trim()
                if (pgnText.isBlank()) return@withContext emptyList()
                val loaded = loadGameFromPgn(pgnText)
                val headers = ChessBoard.parsePgnHeaders(pgnText)
                val white = headers["white"] ?: loaded.white.name
                val black = headers["black"] ?: loaded.black.name
                val whiteElo = headers["whiteelo"]?.toIntOrNull() ?: 1500
                val blackElo = headers["blackelo"]?.toIntOrNull() ?: 1500
                listOf(
                    GameListItem(
                        gameId = "pgn_import_${System.currentTimeMillis()}",
                        white = white,
                        whiteRating = whiteElo,
                        black = black,
                        blackRating = blackElo,
                        result = loaded.result,
                        timeMs = 0L,
                        timeControl = TimeControlFilter.OTHER,
                        accuracy = "-",
                        isWhite = true,
                        rated = true,
                        endTimeSeconds = System.currentTimeMillis() / 1000L,
                        platform = Platform.PGN,
                        pgn = pgnText
                    )
                )
            }
        }
    }

    suspend fun loadFullGame(item: GameListItem, searchUsername: String): LoadedGame = withContext(Dispatchers.IO) {
        when (item.platform) {
            Platform.PGN -> loadGameFromPgn(item.pgn.orEmpty())
            Platform.LICHESS -> {
                val pgn = if (!item.pgn.isNullOrBlank()) {
                    item.pgn
                } else {
                    val req = Request.Builder()
                        .url("https://lichess.org/game/export/${item.gameId}")
                        .header("Accept", "application/x-chess-pgn")
                        .header("User-Agent", "CentichessAndroid/1.0")
                        .build()
                    client.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) throw IllegalStateException("Lichess export failed: ${res.code}")
                        res.body?.string().orEmpty().trim()
                    }
                }
                val headers = ChessBoard.parsePgnHeaders(pgn)
                LoadedGame(
                    username = searchUsername.ifBlank { item.white },
                    pgn = pgn,
                    result = headers["result"] ?: "*",
                    white = PlayerInfo(
                        name = headers["white"] ?: item.white,
                        elo = headers["whiteelo"] ?: item.whiteRating.takeIf { it > 0 }?.toString() ?: "Unrated"
                    ),
                    black = PlayerInfo(
                        name = headers["black"] ?: item.black,
                        elo = headers["blackelo"] ?: item.blackRating.takeIf { it > 0 }?.toString() ?: "Unrated"
                    ),
                    platform = Platform.LICHESS
                )
            }
            Platform.CHESSCOM -> {
                val pgn = item.pgn.orEmpty()
                val headers = ChessBoard.parsePgnHeaders(pgn)
                val whiteName = headers["white"] ?: item.white
                val blackName = headers["black"] ?: item.black
                val (whiteAvatar, blackAvatar) = coroutineScope {
                    val w = async { fetchChessComAvatar(whiteName) }
                    val b = async { fetchChessComAvatar(blackName) }
                    w.await() to b.await()
                }
                LoadedGame(
                    username = searchUsername.ifBlank { whiteName },
                    pgn = pgn,
                    result = headers["result"] ?: "*",
                    white = PlayerInfo(
                        name = whiteName,
                        elo = headers["whiteelo"] ?: item.whiteRating.takeIf { it > 0 }?.toString() ?: "Unrated",
                        avatarUrl = whiteAvatar
                    ),
                    black = PlayerInfo(
                        name = blackName,
                        elo = headers["blackelo"] ?: item.blackRating.takeIf { it > 0 }?.toString() ?: "Unrated",
                        avatarUrl = blackAvatar
                    ),
                    platform = Platform.CHESSCOM
                )
            }
        }
    }

    suspend fun fetchChessComAvatar(username: String): String? = withContext(Dispatchers.IO) {
        if (username.isBlank()) return@withContext null
        avatarCache[username.lowercase()]?.let { return@withContext it }
        try {
            val encoded = URLEncoder.encode(username.trim().lowercase(), "UTF-8")
            val body = executeGet("https://api.chess.com/pub/player/$encoded") ?: return@withContext null
            val avatar = JSONObject(body).optString("avatar", "").takeIf { it.isNotBlank() }
            if (avatar != null) {
                avatarCache[username.lowercase()] = avatar
            }
            avatar
        } catch (_: Exception) {
            null
        }
    }

    fun getCachedAvatar(username: String): String? = avatarCache[username.lowercase()]

    fun processPgnItem(pgnText: String): GameListItem {
        val headers = ChessBoard.parsePgnHeaders(pgnText)
        val white = headers["white"] ?: "White"
        val black = headers["black"] ?: "Black"
        val whiteRating = headers["whiteelo"]?.toIntOrNull() ?: 0
        val blackRating = headers["blackelo"]?.toIntOrNull() ?: 0
        val result = when (headers["result"]) {
            "1-0" -> "win"
            "0-1" -> "loss"
            else -> "draw"
        }
        val timeControl = getTimeControlCategory(headers["timecontrol"])
        val rated = headers["rated"] != "false"

        return GameListItem(
            gameId = abs(pgnText.hashCode()).toString(36),
            white = white,
            whiteRating = whiteRating,
            black = black,
            blackRating = blackRating,
            result = result,
            timeMs = 0L,
            timeControl = timeControl,
            accuracy = "-",
            isWhite = true,
            rated = rated,
            endTimeSeconds = System.currentTimeMillis() / 1000L,
            platform = Platform.PGN,
            pgn = pgnText
        )
    }

    fun loadGameFromPgn(pgn: String): LoadedGame {
        val headers = ChessBoard.parsePgnHeaders(pgn)
        val white = headers["white"] ?: "White"
        val black = headers["black"] ?: "Black"
        return LoadedGame(
            username = white,
            pgn = pgn,
            result = headers["result"] ?: "*",
            white = PlayerInfo(name = white, elo = headers["whiteelo"] ?: "Unrated"),
            black = PlayerInfo(name = black, elo = headers["blackelo"] ?: "Unrated"),
            platform = Platform.PGN
        )
    }

    fun loadEmptyGame(): LoadedGame {
        return LoadedGame(
            username = "White",
            pgn = "",
            result = "*",
            white = PlayerInfo(name = "White", elo = "Unrated"),
            black = PlayerInfo(name = "Black", elo = "Unrated"),
            platform = Platform.PGN
        )
    }

    fun matchesFilters(game: GameListItem, filters: GameFilterState): Boolean {
        if (filters.result != ResultFilter.ALL && game.result != filters.result.id) return false
        if (filters.timeControl != TimeControlFilter.ALL && game.timeControl != filters.timeControl) return false
        if (filters.rated != RatingFilter.ALL) {
            val wantsRated = filters.rated == RatingFilter.RATED
            if (game.rated != wantsRated) return false
        }
        return true
    }

    private fun parseChessComGame(obj: JSONObject, username: String): GameListItem? {
        val pgn = obj.optString("pgn", "")
        if (pgn.isBlank()) return null
        val headers = ChessBoard.parsePgnHeaders(pgn)
        val whiteName = headers["white"] ?: obj.optJSONObject("white")?.optString("username") ?: "White"
        val blackName = headers["black"] ?: obj.optJSONObject("black")?.optString("username") ?: "Black"
        val isWhite = whiteName.equals(username, ignoreCase = true)

        val rawResult = headers["result"] ?: "*"
        val result = when (rawResult) {
            "1-0" -> if (isWhite) "win" else "loss"
            "0-1" -> if (isWhite) "loss" else "win"
            else -> "draw"
        }

        val accuracies = obj.optJSONObject("accuracies")
        val accVal = accuracies?.optDouble(if (isWhite) "white" else "black", Double.NaN)
        val accuracyStr = if (accVal != null && !accVal.isNaN()) String.format("%.1f", accVal) else "-"

        val baseTimeSec = headers["timecontrol"]?.substringBefore("+")?.toLongOrNull() ?: 0L
        val gameUrl = obj.optString("url", "")
        val gameId = gameUrl.substringAfterLast('/').ifBlank { abs(pgn.hashCode()).toString(36) }

        return GameListItem(
            gameId = gameId,
            white = whiteName,
            whiteRating = headers["whiteelo"]?.toIntOrNull()
                ?: obj.optJSONObject("white")?.optInt("rating", 0) ?: 0,
            black = blackName,
            blackRating = headers["blackelo"]?.toIntOrNull()
                ?: obj.optJSONObject("black")?.optInt("rating", 0) ?: 0,
            result = result,
            timeMs = baseTimeSec * 1000L,
            timeControl = getTimeControlCategory(headers["timecontrol"]),
            accuracy = accuracyStr,
            isWhite = isWhite,
            rated = obj.optBoolean("rated", true),
            endTimeSeconds = obj.optLong("end_time", 0L),
            platform = Platform.CHESSCOM,
            pgn = pgn,
            gameUrl = gameUrl
        )
    }

    private fun parseLichessGame(obj: JSONObject, username: String): GameListItem {
        val players = obj.optJSONObject("players")
        val whiteObj = players?.optJSONObject("white")
        val blackObj = players?.optJSONObject("black")
        val whiteName = whiteObj?.optJSONObject("user")?.optString("name", "Anonymous") ?: "Anonymous"
        val blackName = blackObj?.optJSONObject("user")?.optString("name", "Anonymous") ?: "Anonymous"
        val isWhite = whiteName.equals(username, ignoreCase = true)

        val winner = obj.optString("winner", "")
        val result = when (winner) {
            "white" -> if (isWhite) "win" else "loss"
            "black" -> if (isWhite) "loss" else "win"
            else -> "draw"
        }

        val clock = obj.optJSONObject("clock")
        val initialSec = clock?.optInt("initial", 0) ?: 0
        val incrementSec = clock?.optInt("increment", 0) ?: 0
        val totalMinutes = (initialSec + incrementSec * 40) / 60.0
        val timeControl = when {
            totalMinutes < 3.0 -> TimeControlFilter.BULLET
            totalMinutes < 10.0 -> TimeControlFilter.BLITZ
            else -> TimeControlFilter.RAPID
        }

        val sideObj = if (isWhite) whiteObj else blackObj
        val accVal = sideObj?.optJSONObject("analysis")?.optDouble("accuracy", Double.NaN)
        val accuracyStr = if (accVal != null && !accVal.isNaN()) String.format("%.1f", accVal) else "-"

        val lastMoveAt = obj.optLong("lastMoveAt", obj.optLong("createdAt", 0L))

        val openingObj = obj.optJSONObject("opening")
        val openingEco = openingObj?.optString("eco", "").orEmpty()
        val openingTitle = openingObj?.optString("name", "").orEmpty()
        val openingLabel = when {
            openingEco.isNotBlank() && openingTitle.isNotBlank() -> "$openingEco: $openingTitle"
            openingTitle.isNotBlank() -> openingTitle
            else -> null
        }

        return GameListItem(
            gameId = obj.optString("id", ""),
            white = whiteName,
            whiteRating = whiteObj?.optInt("rating", 0) ?: 0,
            black = blackName,
            blackRating = blackObj?.optInt("rating", 0) ?: 0,
            result = result,
            timeMs = initialSec * 1000L,
            timeControl = timeControl,
            accuracy = accuracyStr,
            isWhite = isWhite,
            rated = obj.optBoolean("rated", true),
            endTimeSeconds = lastMoveAt / 1000L,
            platform = Platform.LICHESS,
            pgn = obj.optString("pgn", "").takeIf { it.isNotBlank() },
            gameUrl = "https://lichess.org/${obj.optString("id", "")}",
            openingName = openingLabel
        )
    }

    private fun getTimeControlCategory(timeControlRaw: String?): TimeControlFilter {
        val baseSec = timeControlRaw?.substringBefore("+")?.toDoubleOrNull() ?: 600.0
        val minutes = baseSec / 60.0
        return when {
            minutes < 3.0 -> TimeControlFilter.BULLET
            minutes < 10.0 -> TimeControlFilter.BLITZ
            else -> TimeControlFilter.RAPID
        }
    }

    private fun executeGet(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CentichessAndroid/1.0")
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    }

    private fun executeGetOrThrow(url: String, notFoundMessage: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CentichessAndroid/1.0")
            .build()
        return client.newCall(request).execute().use { response ->
            if (response.code == 404) throw IllegalStateException(notFoundMessage)
            if (!response.isSuccessful) throw IllegalStateException("Request failed: HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
    }
}
