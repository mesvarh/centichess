package com.mtk.centichess.data

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.mtk.centichess.chess.ChessMove

class SoundPlayer(context: Context) {

    private var soundPool: SoundPool? = null
    private val soundIds = mutableMapOf<String, Int>()
    private val loadedIds = mutableSetOf<Int>()

    init {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    loadedIds.add(sampleId)
                }
            }

            val soundFiles = listOf("move", "capture", "check", "castle", "promote")
            for (key in soundFiles) {
                runCatching {
                    context.assets.openFd("sounds/default/$key.mp3").use { afd ->
                        soundIds[key] = pool.load(afd, 1)
                    }
                }
            }
            soundPool = pool
        }
    }

    fun playMoveSound(move: ChessMove, enabled: Boolean) {
        if (!enabled) return
        val pool = soundPool ?: return
        val key = when {
            move.isCheck || move.isCheckmate -> "check"
            move.isKingSideCastle || move.isQueenSideCastle -> "castle"
            move.promotion != null -> "promote"
            move.isCapture -> "capture"
            else -> "move"
        }
        val id = soundIds[key] ?: return
        if (id in loadedIds) {
            runCatching { pool.play(id, 1f, 1f, 1, 0, 1f) }
        }
    }

    fun release() {
        runCatching { soundPool?.release() }
        soundPool = null
    }
}
