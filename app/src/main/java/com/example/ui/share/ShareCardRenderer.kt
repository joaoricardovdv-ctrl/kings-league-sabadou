package com.example.ui.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.remote.TeamDoc
import com.example.data.repository.PlayerWithStats
import com.example.data.repository.RoundWithMatches
import com.example.data.repository.TeamStanding
import com.example.data.repository.TournamentCalculator
import com.example.data.repository.TournamentSnapshot
import com.example.ui.components.resolveBundledCrestDrawable
import java.io.File
import java.io.FileOutputStream

object ShareCardRenderer {
    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    private const val COLOR_BG_TOP = 0xFF07090E.toInt()
    private const val COLOR_BG_BOT = 0xFF101521.toInt()
    private const val COLOR_SURFACE = 0xFF151C2A.toInt()
    private const val COLOR_SURFACE_ALT = 0xFF1B2333.toInt()
    private const val COLOR_BORDER = 0xFF2B3548.toInt()
    private const val COLOR_GOLD = 0xFFD4AF37.toInt()
    private const val COLOR_GOLD_SOFT = 0x33D4AF37
    private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
    private const val COLOR_MUTED = 0xFF94A3B8.toInt()
    private const val COLOR_GREEN = 0xFF16A34A.toInt()
    private const val COLOR_RED = 0xFFE11D2E.toInt()
    private const val COLOR_BLUE = 0xFF38BDF8.toInt()

    fun shareBitmapAndText(
        context: Context,
        bitmap: Bitmap,
        caption: String,
        filePrefix: String
    ): Result<Unit> = runCatching {
        val shareDir = File(context.cacheDir, "share_cards").apply { mkdirs() }
        val file = File(shareDir, "${filePrefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = ClipData.newRawUri("Kings League Sabadou Card", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Compartilhar Card Oficial Kings Sabadou").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun renderGroupsCard(context: Context, snapshot: TournamentSnapshot): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBaseTemplate(canvas, "CLASSIFICAÇÃO POR GRUPOS", "FASE CLASSIFICATÓRIA · 1º E 2º TURNO")

        drawGroupTable(
            context = context,
            canvas = canvas,
            title = "GRUPO A",
            rows = snapshot.groupAStandings,
            topY = 230f
        )

        drawGroupTable(
            context = context,
            canvas = canvas,
            title = "GRUPO B",
            rows = snapshot.groupBStandings,
            topY = 670f
        )

        // Legend box
        val legendRect = RectF(56f, 1110f, WIDTH - 56f, 1235f)
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(legendRect, 20f, 20f, boxPaint)
        canvas.drawRoundRect(legendRect, 20f, 20f, borderPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_GREEN }
        canvas.drawCircle(94f, 1150f, 10f, dotPaint)
        val legPaint = textPaint(26f, COLOR_WHITE, bold = true)
        canvas.drawText("1º e 2º de cada grupo: Classificados para o Mata-Mata", 118f, 1159f, legPaint)

        dotPaint.color = COLOR_RED
        canvas.drawCircle(94f, 1198f, 10f, dotPaint)
        canvas.drawText("3º colocado (último): Rebaixamento (2 rebaixados no total)", 118f, 1207f, legPaint)

        drawFooter(canvas)
        return bitmap
    }

    fun renderGeneralStandingsCard(context: Context, snapshot: TournamentSnapshot): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBaseTemplate(canvas, "CLASSIFICAÇÃO GERAL", "TODOS OS 6 CLUBES · CRITÉRIO SG")

        val cardRect = RectF(56f, 240f, WIDTH - 56f, 1160f)
        canvas.drawRoundRect(cardRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE })
        canvas.drawRoundRect(cardRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })

        val hdrBg = RectF(56f, 240f, WIDTH - 56f, 316f)
        canvas.drawRoundRect(hdrBg, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_ALT })
        val hdrText = textPaint(24f, COLOR_MUTED, bold = true)
        canvas.drawText("#", 88f, 288f, hdrText)
        canvas.drawText("CLUBE", 150f, 288f, hdrText)
        val statHdr = textPaint(24f, COLOR_MUTED, bold = true, align = Paint.Align.CENTER)
        canvas.drawText("P", 650f, 288f, statHdr)
        canvas.drawText("J", 725f, 288f, statHdr)
        canvas.drawText("V", 795f, 288f, statHdr)
        canvas.drawText("GP", 870f, 288f, statHdr)
        canvas.drawText("SG", 960f, 288f, statHdr)

        val rowHeight = 132f
        snapshot.standings.take(6).forEachIndexed { idx, row ->
            val yTop = 326f + idx * rowHeight
            val yCenter = yTop + rowHeight / 2f
            val posColor = when (row.position) {
                1 -> COLOR_GOLD
                2, 3, 4 -> COLOR_GREEN
                else -> COLOR_MUTED
            }
            canvas.drawText(
                "${row.position}",
                96f,
                yCenter + 10f,
                textPaint(30f, posColor, bold = true, align = Paint.Align.CENTER)
            )
            drawTeamCrestCircle(context, canvas, row.team, 178f, yCenter, 30f)
            canvas.drawText(
                "${row.team.name} (${row.team.groupCode})",
                224f,
                yCenter + 10f,
                textPaint(30f, COLOR_WHITE, bold = true)
            )
            canvas.drawText(
                "${row.points}",
                650f,
                yCenter + 10f,
                textPaint(32f, COLOR_GOLD, bold = true, align = Paint.Align.CENTER)
            )
            canvas.drawText("${row.played}", 725f, yCenter + 10f, textPaint(28f, COLOR_WHITE, align = Paint.Align.CENTER))
            canvas.drawText("${row.wins}", 795f, yCenter + 10f, textPaint(28f, COLOR_WHITE, align = Paint.Align.CENTER))
            canvas.drawText("${row.goalsFor}", 870f, yCenter + 10f, textPaint(28f, COLOR_WHITE, align = Paint.Align.CENTER))
            val sgColor = when {
                row.goalDifference > 0 -> COLOR_GREEN
                row.goalDifference < 0 -> COLOR_RED
                else -> COLOR_MUTED
            }
            canvas.drawText(
                TournamentCalculator.formatGoalDifference(row.goalDifference),
                960f,
                yCenter + 10f,
                textPaint(30f, sgColor, bold = true, align = Paint.Align.CENTER)
            )
            if (idx < 5) {
                canvas.drawLine(80f, yTop + rowHeight, WIDTH - 80f, yTop + rowHeight, Paint().apply {
                    color = COLOR_BORDER
                    strokeWidth = 1.5f
                })
            }
        }

        canvas.drawText(
            "Desempate: Pontos › Vitórias › Saldo de Gols (SG) › Gols Pró",
            WIDTH / 2f,
            1220f,
            textPaint(24f, COLOR_MUTED, align = Paint.Align.CENTER)
        )
        drawFooter(canvas)
        return bitmap
    }

    fun renderRoundResultsCard(context: Context, rwm: RoundWithMatches): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stageLabel = when {
            rwm.round.playoffStage -> "FASE MATA-MATA · DECISÃO"
            rwm.round.turnInt == 2 -> "2º TURNO · ${rwm.round.dateLabel.uppercase()}"
            else -> "1º TURNO · ${rwm.round.dateLabel.uppercase()}"
        }
        drawBaseTemplate(canvas, rwm.round.title.uppercase(), stageLabel)

        val matches = rwm.matches.take(4)
        val cardHeight = if (matches.size <= 2) 320f else 240f
        val startY = 260f

        matches.forEachIndexed { idx, md ->
            val top = startY + idx * (cardHeight + 28f)
            val rect = RectF(56f, top, WIDTH - 56f, top + cardHeight)
            canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE })
            canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (rwm.round.playoffStage) COLOR_GOLD else COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            })

            val centerY = top + cardHeight / 2f
            val slotBadge = when (md.match.playoffSlot) {
                "SF1" -> "SEMIFINAL 1"
                "SF2" -> "SEMIFINAL 2"
                "FINAL" -> "GRANDE FINAL"
                else -> "JOGO ${idx + 1} · ${md.match.scheduledTime}"
            }
            canvas.drawText(
                slotBadge,
                WIDTH / 2f,
                top + 42f,
                textPaint(22f, COLOR_GOLD, bold = true, align = Paint.Align.CENTER)
            )

            // Home
            drawTeamCrestCircle(context, canvas, md.homeTeam, 220f, centerY - 6f, 44f)
            canvas.drawText(
                md.homeTeam.shortName,
                220f,
                centerY + 72f,
                textPaint(28f, COLOR_WHITE, bold = true, align = Paint.Align.CENTER)
            )

            // Score
            val scoreText = if (rwm.round.published || md.match.completed || md.normalEvents.isNotEmpty()) {
                "${md.homeGoals}  x  ${md.awayGoals}"
            } else {
                "VS"
            }
            canvas.drawText(
                scoreText,
                WIDTH / 2f,
                centerY + 18f,
                textPaint(64f, COLOR_WHITE, bold = true, align = Paint.Align.CENTER)
            )
            if (md.hasShootout) {
                canvas.drawText(
                    "SHOOTOUT ${md.homeShootout} - ${md.awayShootout}",
                    WIDTH / 2f,
                    centerY + 68f,
                    textPaint(24f, COLOR_BLUE, bold = true, align = Paint.Align.CENTER)
                )
            }

            // Away
            drawTeamCrestCircle(context, canvas, md.awayTeam, WIDTH - 220f, centerY - 6f, 44f)
            canvas.drawText(
                md.awayTeam.shortName,
                WIDTH - 220f,
                centerY + 72f,
                textPaint(28f, COLOR_WHITE, bold = true, align = Paint.Align.CENTER)
            )
        }

        drawFooter(canvas)
        return bitmap
    }

    fun renderBracketCard(context: Context, snapshot: TournamentSnapshot): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBaseTemplate(canvas, "CHAVEAMENTO MATA-MATA", "SEMIFINAIS E GRANDE FINAL")

        val bracket = snapshot.playoffBracket
        val slots = listOf(bracket.semi1, bracket.semi2, bracket.finalMatch)
        slots.forEachIndexed { idx, slot ->
            val top = 250f + idx * 290f
            val rect = RectF(56f, top, WIDTH - 56f, top + 250f)
            val isFinal = slot.slot == "FINAL"
            canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE })
            canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isFinal) COLOR_GOLD else COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = if (isFinal) 3f else 2f
            })
            canvas.drawText(
                slot.label.uppercase(),
                WIDTH / 2f,
                top + 48f,
                textPaint(26f, COLOR_GOLD, bold = true, align = Paint.Align.CENTER)
            )
            val md = slot.matchDetails
            val scoreStr = if (md != null && (md.round.published || md.match.completed || md.normalEvents.isNotEmpty())) {
                "${md.homeGoals} x ${md.awayGoals}"
            } else {
                "VS"
            }
            val cy = top + 148f
            md?.let { drawTeamCrestCircle(context, canvas, it.homeTeam, 160f, cy - 12f, 36f) }
            canvas.drawText(
                slot.homeLabel.take(18),
                290f,
                cy,
                textPaint(28f, COLOR_WHITE, bold = true, align = Paint.Align.CENTER)
            )
            canvas.drawText(scoreStr, WIDTH / 2f, cy + 8f, textPaint(48f, COLOR_GOLD, bold = true, align = Paint.Align.CENTER))
            canvas.drawText(
                slot.awayLabel.take(18),
                WIDTH - 290f,
                cy,
                textPaint(28f, COLOR_WHITE, bold = true, align = Paint.Align.CENTER)
            )
            md?.let { drawTeamCrestCircle(context, canvas, it.awayTeam, WIDTH - 160f, cy - 12f, 36f) }
            if (slot.winnerTeam != null) {
                canvas.drawText(
                    if (isFinal) "CAMPEÃO: ${slot.winnerTeam.name.uppercase()}" else "AVANÇA: ${slot.winnerTeam.name}",
                    WIDTH / 2f,
                    top + 224f,
                    textPaint(24f, COLOR_GREEN, bold = true, align = Paint.Align.CENTER)
                )
            }
        }
        drawFooter(canvas)
        return bitmap
    }

    fun renderTopRankingCard(
        context: Context,
        isTopScorers: Boolean,
        players: List<PlayerWithStats>
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val title = if (isTopScorers) "TOP ARTILHARIA OFICIAL" else "LÍDERES EM ASSISTÊNCIAS"
        val subtitle = if (isTopScorers) "GOLEADORES DA KINGS LEAGUE SABADOU" else "GARÇONS DECISIVOS DO TORNEIO"
        val metric = if (isTopScorers) "GOLS" else "ASSIST."
        drawBaseTemplate(canvas, title, subtitle)

        val topPlayers = players.take(6)
        topPlayers.forEachIndexed { idx, pws ->
            val top = 248f + idx * 165f
            val rect = RectF(56f, top, WIDTH - 56f, top + 142f)
            val isFirst = idx == 0
            canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isFirst) 0xFF1F1B10.toInt() else COLOR_SURFACE
            })
            canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isFirst) COLOR_GOLD else COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = if (isFirst) 3f else 2f
            })

            val cy = top + 71f
            val rankColor = when (idx) {
                0 -> COLOR_GOLD
                1 -> 0xFFE2E8F0.toInt()
                2 -> 0xFFCD7F32.toInt()
                else -> COLOR_MUTED
            }
            canvas.drawText(
                "${idx + 1}º",
                114f,
                cy + 14f,
                textPaint(40f, rankColor, bold = true, align = Paint.Align.CENTER)
            )
            pws.team?.let { drawTeamCrestCircle(context, canvas, it, 200f, cy, 34f) }
            canvas.drawText(
                pws.player.name.take(22),
                260f,
                cy - 4f,
                textPaint(34f, COLOR_WHITE, bold = true)
            )
            canvas.drawText(
                "${pws.team?.name ?: "Sem Clube"} · #${pws.player.jerseyInt}",
                260f,
                cy + 34f,
                textPaint(24f, COLOR_MUTED)
            )
            val statVal = if (isTopScorers) pws.goals else pws.assists
            canvas.drawText(
                statVal.toString(),
                WIDTH - 135f,
                cy + 8f,
                textPaint(50f, if (isFirst) COLOR_GOLD else COLOR_WHITE, bold = true, align = Paint.Align.CENTER)
            )
            canvas.drawText(
                metric,
                WIDTH - 135f,
                cy + 40f,
                textPaint(20f, COLOR_MUTED, bold = true, align = Paint.Align.CENTER)
            )
        }

        drawFooter(canvas)
        return bitmap
    }

    fun buildGroupsCaption(snapshot: TournamentSnapshot): String {
        val sb = StringBuilder("🏆 *KINGS LEAGUE SABADOU — GRUPOS A & B*\n\n")
        sb.append("*GRUPO A*\n")
        snapshot.groupAStandings.forEach { st ->
            val icon = if (st.position <= 2) "✅" else "🔻"
            sb.append("$icon ${st.position}º ${st.team.name}: ${st.points} pts (SG ${TournamentCalculator.formatGoalDifference(st.goalDifference)})\n")
        }
        sb.append("\n*GRUPO B*\n")
        snapshot.groupBStandings.forEach { st ->
            val icon = if (st.position <= 2) "✅" else "🔻"
            sb.append("$icon ${st.position}º ${st.team.name}: ${st.points} pts (SG ${TournamentCalculator.formatGoalDifference(st.goalDifference)})\n")
        }
        sb.append("\n_1º e 2º: Mata-Mata | 3º colocado de cada grupo: Rebaixamento_")
        return sb.toString()
    }

    fun buildGeneralCaption(snapshot: TournamentSnapshot): String =
        TournamentCalculator.buildWhatsAppShareText(snapshot)

    fun buildRoundCaption(rwm: RoundWithMatches): String {
        val sb = StringBuilder("⚽ *KINGS LEAGUE SABADOU — ${rwm.round.title}*\n\n")
        rwm.matches.forEach { md ->
            val so = if (md.hasShootout) " (SO ${md.homeShootout}-${md.awayShootout})" else ""
            sb.append("• ${md.homeTeam.shortName} ${md.homeGoals} x ${md.awayGoals} ${md.awayTeam.shortName}$so\n")
        }
        return sb.toString()
    }

    fun buildBracketCaption(snapshot: TournamentSnapshot): String {
        val b = snapshot.playoffBracket
        return buildString {
            append("🔥 *MATA-MATA — KINGS LEAGUE SABADOU*\n\n")
            append("• Semifinal 1: ${b.semi1.homeLabel} x ${b.semi1.awayLabel}\n")
            append("• Semifinal 2: ${b.semi2.homeLabel} x ${b.semi2.awayLabel}\n")
            append("• Grande Final: ${b.finalMatch.homeLabel} x ${b.finalMatch.awayLabel}\n")
            b.championTeam?.let { append("\n🏆 CAMPEÃO: *${it.name}*!") }
        }
    }

    fun buildRankingCaption(isTopScorers: Boolean, players: List<PlayerWithStats>): String {
        val title = if (isTopScorers) "⚽ *ARTILHARIA — KINGS LEAGUE SABADOU*" else "🎯 *ASSISTÊNCIAS — KINGS LEAGUE SABADOU*"
        val sb = StringBuilder("$title\n\n")
        players.take(5).forEachIndexed { idx, pws ->
            val v = if (isTopScorers) pws.goals else pws.assists
            val unit = if (isTopScorers) "gols" else "assist."
            sb.append("${idx + 1}º ${pws.player.name} (${pws.team?.shortName ?: "-"}) — *$v $unit*\n")
        }
        return sb.toString()
    }

    private fun drawBaseTemplate(canvas: Canvas, title: String, subtitle: String) {
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                COLOR_BG_TOP, COLOR_BG_BOT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        // Top Gold Accent Bar
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 14f, Paint().apply { color = COLOR_GOLD })

        // Brand tag
        val badgeRect = RectF(56f, 44f, 410f, 92f)
        canvas.drawRoundRect(badgeRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_GOLD_SOFT })
        canvas.drawText(
            "KINGS LEAGUE SABADOU",
            233f,
            76f,
            textPaint(23f, COLOR_GOLD, bold = true, align = Paint.Align.CENTER)
        )

        canvas.drawText(title, 56f, 152f, textPaint(46f, COLOR_WHITE, bold = true))
        canvas.drawText(subtitle, 56f, 194f, textPaint(24f, COLOR_MUTED, bold = true))
    }

    private fun drawGroupTable(
        context: Context,
        canvas: Canvas,
        title: String,
        rows: List<TeamStanding>,
        topY: Float
    ) {
        val cardHeight = 408f
        val rect = RectF(56f, topY, WIDTH - 56f, topY + cardHeight)
        canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE })
        canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })

        val headerRect = RectF(56f, topY, WIDTH - 56f, topY + 72f)
        canvas.drawRoundRect(headerRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_ALT })
        canvas.drawText(title, 90f, topY + 46f, textPaint(30f, COLOR_GOLD, bold = true))
        val colHdr = textPaint(22f, COLOR_MUTED, bold = true, align = Paint.Align.CENTER)
        canvas.drawText("P", 650f, topY + 46f, colHdr)
        canvas.drawText("J", 730f, topY + 46f, colHdr)
        canvas.drawText("V", 805f, topY + 46f, colHdr)
        canvas.drawText("SG", 920f, topY + 46f, colHdr)

        rows.take(3).forEachIndexed { idx, row ->
            val rTop = topY + 84f + idx * 102f
            val rCenter = rTop + 50f
            val zoneColor = if (row.position <= 2) COLOR_GREEN else COLOR_RED
            canvas.drawRoundRect(
                RectF(72f, rTop + 14f, 82f, rTop + 86f),
                6f, 6f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zoneColor }
            )
            canvas.drawText(
                "${row.position}º",
                114f,
                rCenter + 10f,
                textPaint(28f, COLOR_WHITE, bold = true, align = Paint.Align.CENTER)
            )
            drawTeamCrestCircle(context, canvas, row.team, 178f, rCenter, 28f)
            canvas.drawText(
                row.team.name,
                222f,
                rCenter + 10f,
                textPaint(30f, COLOR_WHITE, bold = true)
            )
            canvas.drawText(
                "${row.points}",
                650f,
                rCenter + 10f,
                textPaint(30f, COLOR_GOLD, bold = true, align = Paint.Align.CENTER)
            )
            canvas.drawText("${row.played}", 730f, rCenter + 10f, textPaint(26f, COLOR_WHITE, align = Paint.Align.CENTER))
            canvas.drawText("${row.wins}", 805f, rCenter + 10f, textPaint(26f, COLOR_WHITE, align = Paint.Align.CENTER))
            val sgColor = when {
                row.goalDifference > 0 -> COLOR_GREEN
                row.goalDifference < 0 -> COLOR_RED
                else -> COLOR_MUTED
            }
            canvas.drawText(
                TournamentCalculator.formatGoalDifference(row.goalDifference),
                920f,
                rCenter + 10f,
                textPaint(28f, sgColor, bold = true, align = Paint.Align.CENTER)
            )
        }
    }

    private fun drawFooter(canvas: Canvas) {
        canvas.drawLine(56f, 1272f, WIDTH - 56f, 1272f, Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 2f
        })
        canvas.drawText(
            "KINGS LEAGUE SABADOU · OFICIAL",
            WIDTH / 2f,
            1312f,
            textPaint(22f, COLOR_MUTED, bold = true, align = Paint.Align.CENTER)
        )
    }

    private fun drawTeamCrestCircle(
        context: Context,
        canvas: Canvas,
        team: TeamDoc,
        cx: Float,
        cy: Float,
        radius: Float
    ) {
        val bundledRes = resolveBundledCrestDrawable(team.crestImageKey)
        val bmp = bundledRes?.let { resId ->
            runCatching { BitmapFactory.decodeResource(context.resources, resId) }.getOrNull()
        }
        val dst = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        if (bmp != null) {
            canvas.save()
            val clip = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
            canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_GOLD
                style = Paint.Style.STROKE
                strokeWidth = 2f
            })
        } else {
            val fillColor = runCatching { Color.parseColor(team.primaryColorHex) }.getOrDefault(0xFF132054.toInt())
            canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor })
            canvas.drawText(
                team.shortName.take(3),
                cx,
                cy + 9f,
                textPaint(radius * 0.65f, COLOR_WHITE, bold = true, align = Paint.Align.CENTER)
            )
        }
    }

    private fun textPaint(
        size: Float,
        color: Int,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = size
        this.color = color
        this.textAlign = align
        this.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
}
