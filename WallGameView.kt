package com.example.wallflips.pen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class WallGameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {
    private val lock = Any()
    @Volatile private var running = false
    @Volatile private var paused = false
    private var loop: Thread? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = Random(System.nanoTime())
    private var w = 1f
    private var h = 1f
    private var lastFrame = 0L
    private var cameraY = 0f
    private var best = context.getSharedPreferences("wallflip", Context.MODE_PRIVATE).getInt("best", 0)
    private var score = 0
    private var coins = 0
    private var gameOver = false
    private var started = false
    private var playerX = 0f
    private var playerY = 0f
    private var vx = 0f
    private var vy = 0f
    private var radius = 22f
    private var wallSide = -1
    private var airFlip = true
    private var rotation = 0f
    private var shake = 0f
    private var wallTouchTime = 0f
    private var fragileTouching = false
    private val platforms = mutableListOf<Platform>()
    private val pickups = mutableListOf<Pickup>()
    private val particles = mutableListOf<Particle>()
    private var spawnY = 0f

    private data class Platform(
        var side: Int, var y: Float, var height: Float, var type: Int,
        var broken: Boolean = false, var touch: Float = 0f, var phase: Float = 0f
    )
    private data class Pickup(var x: Float, var y: Float, var taken: Boolean = false)
    private data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float)

    init {
        holder.addCallback(this)
        isFocusable = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        resetGame()
        running = true
        loop = Thread(this, "WallFlipGameLoop").also { it.start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        w = width.toFloat().coerceAtLeast(1f)
        h = height.toFloat().coerceAtLeast(1f)
        radius = min(w, h) * 0.035f
        if (!started) resetGame()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        loop?.join(500)
        loop = null
    }

    fun pauseGame() { paused = true }
    fun resumeGame() { paused = false }
    fun shutdown() { running = false; loop?.join(500) }

    fun onExternalJump() {
        synchronized(lock) {
            if (gameOver) resetGame() else jump()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            synchronized(lock) {
                if (gameOver) resetGame() else jump()
            }
            return true
        }
        return true
    }

    private fun resetGame() {
        score = 0; coins = 0; cameraY = 0f; gameOver = false; started = true
        playerX = if (w > 2f) w * 0.13f else 40f
        playerY = if (h > 2f) h * 0.55f else 400f
        vx = 0f; vy = 0f; wallSide = -1; airFlip = true; rotation = 0f
        shake = 0f; wallTouchTime = 0f; fragileTouching = false
        platforms.clear(); pickups.clear(); particles.clear()
        spawnY = playerY - h * 0.65f
        repeat(9) { spawnPlatform() }
        best = max(best, score)
    }

    private fun jump() {
        if (!started || gameOver) return
        if (abs(vx) < 1f && abs(vy) < 1f) {
            // First jump from the starting wall.
        }
        if (abs(vx) < 1f && (playerX < w * 0.35f || playerX > w * 0.65f)) {
            wallSide = if (playerX < w / 2f) -1 else 1
            vx = -wallSide * w * 0.72f
            vy = -h * 0.83f
            airFlip = true
            wallTouchTime = 0f
            emitDust()
        } else if (airFlip) {
            airFlip = false
            rotation += if (vx >= 0) 360f else -360f
            vx = -vx * 0.72f
            vy = min(vy, -h * 0.72f)
            emitBurst()
        }
    }

    override fun run() {
        while (running) {
            if (paused) { Thread.sleep(40); continue }
            val now = System.nanoTime()
            val dt = if (lastFrame == 0L) 0.016f else ((now - lastFrame) / 1_000_000_000f).coerceIn(0.001f, 0.035f)
            lastFrame = now
            synchronized(lock) { update(dt) }
            val canvas = try { holder.lockCanvas() } catch (_: Exception) { null }
            if (canvas != null) {
                synchronized(holder) { drawGame(canvas) }
                holder.unlockCanvasAndPost(canvas)
            }
            Thread.sleep(12)
        }
    }

    private fun update(dt: Float) {
        if (gameOver || w < 2f || h < 2f) return
        val gravity = h * 1.55f
        vy += gravity * dt
        vx *= (1f - 0.12f * dt)
        playerX += vx * dt
        playerY += vy * dt
        rotation += (vx * dt * 0.08f)
        if (playerY < cameraY + h * 0.35f) cameraY = playerY - h * 0.35f
        score = max(score, ((-cameraY + h * 0.55f) / 10f).toInt().coerceAtLeast(0) + coins * 25)

        // Soft wall contact: the character slides down until a jump input arrives.
        val nearLeft = playerX - radius <= 12f
        val nearRight = playerX + radius >= w - 12f
        if ((nearLeft && vx < 0f) || (nearRight && vx > 0f)) {
            playerX = if (nearLeft) radius + 12f else w - radius - 12f
            vx = 0f
            wallSide = if (nearLeft) -1 else 1
            wallTouchTime += dt
            vy = max(vy, h * 0.12f)
            if (!fragileTouching) { fragileTouching = true; emitDust() }
            if (wallTouchTime > 0.5f) {
                val fragile = platforms.firstOrNull { it.type == 2 && abs((it.y - cameraY) - playerY) < it.height + radius }
                if (fragile != null) {
                    fragile.broken = true
                    shake = 5f
                    wallTouchTime = 0f
                }
            }
        } else {
            wallTouchTime = 0f
            fragileTouching = false
        }

        // Platforms and hazards.
        val screenY = playerY - cameraY
        for (pl in platforms) {
            if (pl.broken) continue
            val py = pl.y - cameraY
            if (pl.type == 3) pl.phase += dt * 2f
            val movingOffset = if (pl.type == 3) kotlin.math.sin(pl.phase) * w * 0.10f else 0f
            val px = if (pl.side == -1) 12f + movingOffset else w - 12f - movingOffset
            val hitX = abs(playerX - px) < radius + 26f
            val hitY = abs(playerY - pl.y) < radius + pl.height
            if (hitX && hitY) {
                when (pl.type) {
                    1 -> endGame()
                    2 -> { pl.touch += dt; if (pl.touch >= 0.5f) { pl.broken = true; shake = 5f } }
                    3 -> { vx = -pl.side * w * 0.65f; vy = -h * 0.95f; airFlip = true; emitBurst() }
                    4 -> { vy = -h * 1.35f; airFlip = true; emitBurst() }
                }
            }
        }
        // Pickups.
        pickups.forEach { item ->
            if (!item.taken && abs(playerX - item.x) < radius + 18f && abs(playerY - item.y) < radius + 18f) {
                item.taken = true; coins++; emitBurst()
            }
        }
        pickups.removeAll { it.taken || it.y > cameraY + h + 200f }
        platforms.removeAll { it.broken || it.y > cameraY + h + 250f }
        while (spawnY > cameraY - h * 1.8f) spawnPlatform()
        particles.forEach { it.x += it.vx * dt; it.y += it.vy * dt; it.vy += gravity * 0.25f * dt; it.life -= dt }
        particles.removeAll { it.life <= 0f }
        shake = max(0f, shake - dt * 20f)
        if (playerX < -radius || playerX > w + radius || screenY > h + radius * 2) endGame()
    }

    private fun spawnPlatform() {
        val side = if (rnd.nextBoolean()) -1 else 1
        val type = when (rnd.nextInt(100)) { in 0..13 -> 1; in 14..29 -> 2; in 30..42 -> 3; in 43..51 -> 4; else -> 0 }
        val y = spawnY
        platforms.add(Platform(side, y, h * 0.12f, type, phase = rnd.nextFloat() * 6f))
        if (rnd.nextInt(100) < 75) pickups.add(Pickup(w * (if (side == -1) 0.68f else 0.32f), y - h * 0.22f))
        spawnY -= h * (0.43f + rnd.nextFloat() * 0.23f)
    }

    private fun emitDust() {
        repeat(7) {
            particles.add(Particle(playerX, playerY, rnd.nextFloat() * 150f - 75f, rnd.nextFloat() * -160f, 0.35f))
        }
    }
    private fun emitBurst() {
        repeat(14) {
            val a = rnd.nextFloat() * 6.28f
            val speed = 80f + rnd.nextFloat() * 230f
            particles.add(Particle(playerX, playerY, kotlin.math.cos(a) * speed, kotlin.math.sin(a) * speed, 0.45f))
        }
    }
    private fun endGame() {
        gameOver = true
        best = max(best, score)
        context.getSharedPreferences("wallflip", Context.MODE_PRIVATE).edit().putInt("best", best).apply()
        shake = 12f
    }

    private fun drawGame(c: Canvas) {
        c.save()
        if (shake > 0f) c.translate(rnd.nextFloat() * shake - shake / 2f, rnd.nextFloat() * shake - shake / 2f)
        c.drawColor(Color.rgb(13, 18, 37))
        // Background stars/grid.
        p.color = Color.rgb(27, 36, 65); p.strokeWidth = 1f
        var gy = -((cameraY % 90f) + 90f) % 90f
        while (gy < h) { c.drawLine(0f, gy, w, gy, p); gy += 90f }
        // Side walls.
        p.color = Color.rgb(55, 75, 112); c.drawRect(0f, 0f, 12f, h, p); c.drawRect(w - 12f, 0f, w, h, p)
        // platforms/hazards
        platforms.forEach { pl ->
            if (pl.broken) return@forEach
            val py = pl.y - cameraY
            if (py < -150f || py > h + 150f) return@forEach
            val moving = if (pl.type == 3) kotlin.math.sin(pl.phase) * w * 0.10f else 0f
            val px = if (pl.side == -1) 12f + moving else w - 12f - moving
            val rect = if (pl.side == -1) RectF(px, py - pl.height, px + 34f, py + pl.height) else RectF(px - 34f, py - pl.height, px, py + pl.height)
            p.color = when (pl.type) { 1 -> Color.rgb(255, 75, 96); 2 -> Color.rgb(222, 165, 82); 3 -> Color.rgb(77, 190, 255); 4 -> Color.rgb(182, 112, 255); else -> Color.rgb(65, 220, 170) }
            c.drawRoundRect(rect, 12f, 12f, p)
            if (pl.type == 1) {
                p.color = Color.WHITE
                val count = 3
                for (i in 0 until count) {
                    val sx = rect.left + 5f + i * 9f
                    val path = Path().apply { moveTo(sx, rect.centerY + 8f); lineTo(sx + 5f, rect.centerY - 7f); lineTo(sx + 10f, rect.centerY + 8f); close() }
                    c.drawPath(path, p)
                }
            }
        }
        // coins
        pickups.forEach {
            if (!it.taken) {
                p.color = Color.rgb(255, 211, 77)
                c.drawCircle(it.x, it.y - cameraY, 11f, p)
                p.color = Color.rgb(255, 244, 180); c.drawCircle(it.x - 3f, it.y - cameraY - 3f, 3f, p)
            }
        }
        // particles
        particles.forEach { part ->
            p.color = Color.argb((part.life / 0.45f * 210).toInt().coerceIn(0, 210), 120, 220, 205)
            c.drawCircle(part.x, part.y - cameraY, max(2f, part.life * 9f), p)
        }
        // character with simple tumble rotation
        c.save()
        c.rotate(rotation, playerX, playerY - cameraY)
        p.color = Color.rgb(255, 222, 185)
        c.drawCircle(playerX, playerY - cameraY, radius, p)
        p.color = Color.rgb(46, 53, 80)
        c.drawCircle(playerX - radius * .32f, playerY - cameraY - radius * .12f, radius * .10f, p)
        c.drawCircle(playerX + radius * .32f, playerY - cameraY - radius * .12f, radius * .10f, p)
        p.color = Color.rgb(255, 112, 112); p.strokeWidth = 4f
        c.drawLine(playerX - 7f, playerY - cameraY + 10f, playerX + 7f, playerY - cameraY + 10f, p)
        c.restore()
        // HUD
        p.color = Color.WHITE; p.textSize = 30f; p.typeface = android.graphics.Typeface.create("sans-serif", 1)
        c.drawText("SCORE  $score", 28f, 52f, p)
        p.textSize = 19f; p.color = Color.rgb(255, 211, 77)
        c.drawText("COINS  $coins     BEST  $best", 28f, 82f, p)
        p.textSize = 16f; p.color = Color.rgb(175, 190, 220)
        c.drawText("Касание или кнопка S Pen — прыжок", 28f, h - 30f, p)
        if (gameOver) {
            p.color = 0xCC080D1D.toInt(); c.drawRect(0f, 0f, w, h, p)
            p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = 42f
            c.drawText("GAME OVER", w / 2f, h / 2f - 50f, p)
            p.textSize = 24f; c.drawText("Счёт: $score   Рекорд: $best", w / 2f, h / 2f, p)
            p.textSize = 18f; p.color = Color.rgb(255, 211, 77)
            c.drawText("Нажми экран или кнопку S Pen", w / 2f, h / 2f + 55f, p)
            p.textAlign = Paint.Align.LEFT
        }
        c.restore()
    }
}
