package com.tiwari.browser

import java.util.Random

/**
 * Rules of the TIWARI runner: a small offline jumping game. Pure logic, no Android, no network, nothing stored.
 * World units: the track is 700 wide, the runner stands on ground level 0 and jumps up (y > 0). Time comes in as seconds per step.
 */
class RunnerGame(private val rnd: Random = Random()) {
    enum class State { READY, RUNNING, OVER }
    class Block(var x: Float, val w: Float, val h: Float)
    companion object {
        const val W = 700f; const val RUNNER_X = 120f; const val RUNNER_W = 40f; const val RUNNER_H = 50f
        const val GRAVITY = 2800f; const val JUMP_V = 950f; const val START_SPEED = 380f; const val MAX_SPEED = 900f; const val ACCEL = 8f
        const val MAX_STEP = 0.05f   // a long pause or a slow frame never jumps the game ahead
        const val SKIN = 6f          // the box that counts for a hit is a little smaller than the drawn one
    }
    var state = State.READY; private set
    var y = 0f; private set
    var vy = 0f; private set
    var speed = START_SPEED; private set
    var dist = 0f; private set
    var best = 0; private set
    val blocks = ArrayList<Block>()
    private var untilNext = 0f
    val score get() = (dist / 10f).toInt()

    /** One action for every control: start, jump, or play again. */
    fun jump() {
        when (state) {
            State.READY -> { state = State.RUNNING; vy = JUMP_V }
            State.RUNNING -> if (y <= 0f) vy = JUMP_V
            State.OVER -> reset()
        }
    }
    fun reset() { state = State.READY; y = 0f; vy = 0f; speed = START_SPEED; dist = 0f; blocks.clear(); untilNext = 600f }

    fun step(dtIn: Float) {
        if (state != State.RUNNING || dtIn <= 0f || dtIn.isNaN()) return
        val dt = minOf(dtIn, MAX_STEP)
        vy -= GRAVITY * dt; y += vy * dt
        if (y <= 0f) { y = 0f; vy = 0f }
        speed = minOf(MAX_SPEED, speed + ACCEL * dt)
        val d = speed * dt
        dist += d; untilNext -= d
        blocks.forEach { it.x -= d }
        blocks.removeAll { it.x + it.w < 0f }
        if (untilNext <= 0f) {
            blocks.add(Block(W, 25f + rnd.nextInt(21), 40f + rnd.nextInt(31)))
            untilNext = speed * 0.9f + 220f + rnd.nextInt(380)   // always room to land and jump again
        }
        for (b in blocks) {
            val hitX = b.x + SKIN < RUNNER_X + RUNNER_W - SKIN && b.x + b.w - SKIN > RUNNER_X + SKIN
            if (hitX && y < b.h - SKIN) { state = State.OVER; best = maxOf(best, score); return }
        }
    }
}
